// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import android.content.*;
import android.database.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.text.*;
import java.util.*;
final class Files {
    static final String FOLDER=Environment.DIRECTORY_MOVIES+"/QVR Watch/";
    static final Uri COLLECTION=MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
    static final class Entry { Uri uri;String name;long duration,size; }
    // The lock covers only these two notes and the recovery list. Reading, saving and deleting videos happen outside it,
    // so checking an old clip can never hold up the one being recorded. An open recorder is never inspected or discarded.
    private static Uri active;
    private static boolean opening;
    private static final Set<Uri> recovering=new HashSet<>();
    private static final String PENDING="pendingVideos";
    private static Set<String> pending(Context c){
        SharedPreferences prefs=c.getSharedPreferences("watch",0);
        Set<String> all=new LinkedHashSet<>(prefs.getStringSet(PENDING,Collections.emptySet()));
        String legacy=prefs.getString("pending","");
        if(!legacy.isEmpty())all.add(legacy);
        return all;
    }
    private static boolean save(Context c,Set<String> all){
        return c.getSharedPreferences("watch",0).edit().putStringSet(PENDING,all).remove("pending").commit();
    }
    static synchronized ArrayList<Uri> recoverable(Context c){
        ArrayList<Uri> result=new ArrayList<>();
        for(String item:pending(c)){
            Uri u=Uri.parse(item);
            if(!u.equals(active))result.add(u);
        }
        return result;
    }
    static Uri create(Context c) throws IOException {
        synchronized(Files.class){
            if(active!=null||opening)throw new IOException("Previous recording is still closing");
            opening=true;
        }
        try{
            ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.DISPLAY_NAME,"QVR_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.UK).format(new Date())+".mp4");
            v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");v.put(MediaStore.Video.Media.RELATIVE_PATH,FOLDER);v.put(MediaStore.Video.Media.IS_PENDING,1);
            Uri u=c.getContentResolver().insert(COLLECTION,v);if(u==null)throw new IOException("Cannot create recording in Movies/QVR Watch");
            boolean noted;
            synchronized(Files.class){
                Set<String> all=pending(c);all.add(u.toString());
                noted=save(c,all);
                if(noted)active=u;else forget(c,u);
            }
            if(!noted){
                c.getContentResolver().delete(u,null,null);
                throw new IOException("Cannot save recording recovery information");
            }
            return u;
        }finally{synchronized(Files.class){opening=false;}}
    }
    private static synchronized void forget(Context c,Uri u){
        Set<String> all=pending(c);all.remove(u.toString());save(c,all);
    }
    private static void publish(Context c,Uri u){
        ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.IS_PENDING,0);
        if(c.getContentResolver().update(u,v,null,null)!=1)throw new IllegalStateException("Recording was not published");
        forget(c,u);
    }
    static boolean finish(Context c,Uri u,boolean started){
        synchronized(Files.class){if(!u.equals(active))return false;}
        try{
            if(!started){
                c.getContentResolver().delete(u,null,null);
                forget(c,u);
                return false;
            }
            // A recorder can stop without complaint and still leave nothing to play. Only a video with a length is saved.
            // Anything else keeps its place in Recordings, where it can be tried again.
            if(settledDuration(c,u)<=0)return false;
            publish(c,u);
            return true;
        }catch(Exception e){return false;}
        finally{
            synchronized(Files.class){active=null;}
            c.getSharedPreferences("watch",0).edit().putLong("captureClosed",SystemClock.elapsedRealtime()).apply();
        }
    }
    /** The file has only just been closed, so a length that cannot be read yet gets a few short tries. */
    private static long settledDuration(Context c,Uri u){
        long duration=duration(c,u);
        for(int i=0;i<3&&duration<0;i++){
            try{Thread.sleep(150);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
            duration=duration(c,u);
        }
        return duration;
    }
    static synchronized boolean needsRecovery(Context c,Uri u){
        return u!=null&&pending(c).contains(u.toString());
    }
    static String recover(Context c,Uri u,boolean discard){
        synchronized(Files.class){
            if(u.equals(active)||!needsRecovery(c,u)||!recovering.add(u))return "Recording changed. Refresh the list.";
        }
        try{
            // An interrupted preference commit can leave a reference to an already published video.
            try(Cursor cur=c.getContentResolver().query(u,new String[]{MediaStore.Video.Media.IS_PENDING},null,null,null)){
                if(cur==null)return "Cannot check recording. Try again later.";
                if(!cur.moveToFirst()){forget(c,u);return "Recording no longer available";}
                if(cur.getInt(0)==0){forget(c,u);return "Already saved";}
            }
            if(discard){
                if(c.getContentResolver().delete(u,MediaStore.Video.Media.IS_PENDING+"=1",null)!=1)return "Cannot discard recording";
                forget(c,u);
                return "Discarded";
            }
            long duration=duration(c,u);
            if(duration<0)return "Cannot read video yet. Try again later.";
            if(duration==0)return "No playable duration. File retained for retry.";
            publish(c,u);
            return "Saved";
        }catch(Exception e){return "Pending recovery. Try again later.";}
        finally{synchronized(Files.class){recovering.remove(u);}}
    }
    static void recover(Context c){
        for(Uri u:recoverable(c))WatchService.settled(u,recover(c,u,false));
    }
    /** Throws when the list cannot be read, so a failure is never mistaken for having no recordings. */
    static ArrayList<Entry> list(Context c,java.util.function.BooleanSupplier wanted) throws IOException {
        ArrayList<Entry> files=new ArrayList<Entry>();
        String[] columns={MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.DURATION,MediaStore.Video.Media.SIZE};
        try(Cursor cursor=c.getContentResolver().query(COLLECTION,columns,MediaStore.Video.Media.RELATIVE_PATH+"=? AND "+MediaStore.Video.Media.IS_PENDING+"=0",new String[]{FOLDER},MediaStore.Video.Media.DATE_ADDED+" DESC")) {
            if(cursor==null)throw new IOException("Cannot check recording. Try again later.");
            while(wanted.getAsBoolean()&&cursor.moveToNext()){Entry e=new Entry();e.uri=ContentUris.withAppendedId(COLLECTION,cursor.getLong(0));e.name=cursor.getString(1);e.duration=cursor.getLong(2);if(e.duration<=0)e.duration=duration(c,e.uri);e.size=cursor.getLong(3);files.add(e);}
        }return files;
    }
    static long duration(Context c,Uri uri) {
        MediaMetadataRetriever r=null;ParcelFileDescriptor file=null;
        try{
            r=new MediaMetadataRetriever();
            try{r.setDataSource(c,uri);}
            catch(RuntimeException e){file=c.getContentResolver().openFileDescriptor(uri,"r");r.setDataSource(file.getFileDescriptor());}
            return Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        }catch(Exception ignored){return -1;}
        finally{
            try{if(r!=null)r.release();}catch(Exception ignored){}
            try{if(file!=null)file.close();}catch(Exception ignored){}
        }
    }
    /** All the storage there is, used or not. No recording can grow this large. */
    static long capacity() { return new StatFs(Environment.getExternalStorageDirectory().getPath()).getTotalBytes(); }
    static long free() { return new StatFs(Environment.getExternalStorageDirectory().getPath()).getAvailableBytes(); }
}
