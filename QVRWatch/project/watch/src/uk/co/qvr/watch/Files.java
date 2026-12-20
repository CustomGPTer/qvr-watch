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
    static Uri create(Context c) throws IOException {
        if(!c.getSharedPreferences("watch",0).getString("pending","").isEmpty()){recover(c);if(!c.getSharedPreferences("watch",0).getString("pending","").isEmpty())throw new IOException("Previous recording still needs finalisation; reopen the watch app");}
        ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.DISPLAY_NAME,"QVR_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.UK).format(new Date())+".mp4");
        v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");v.put(MediaStore.Video.Media.RELATIVE_PATH,FOLDER);v.put(MediaStore.Video.Media.IS_PENDING,1);
        Uri u=c.getContentResolver().insert(COLLECTION,v);if(u==null)throw new IOException("Cannot create recording in Movies/QVR Watch");
        c.getSharedPreferences("watch",0).edit().putString("pending",u.toString()).commit();return u;
    }
    static void finish(Context c,Uri u,boolean valid) {
        if(u==null)return;
        if(valid){ ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.IS_PENDING,0);if(c.getContentResolver().update(u,v,null,null)==0)throw new IllegalStateException("Recording entry disappeared"); }
        else c.getContentResolver().delete(u,null,null);
        c.getSharedPreferences("watch",0).edit().remove("pending").commit();
    }
    static void recover(Context c) {
        String p=c.getSharedPreferences("watch",0).getString("pending","");if(p.isEmpty())return;
        Uri u=Uri.parse(p);MediaMetadataRetriever r=new MediaMetadataRetriever();boolean valid=false;long duration=0;
        try{r.setDataSource(c,u);String d=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);duration=Long.parseLong(d);valid=duration>0;}catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}
        try{finish(c,u,valid);}catch(Exception ignored){}
    }
    static ArrayList<Entry> list(Context c) {
        ArrayList<Entry> files=new ArrayList<Entry>();
        String[] columns={MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.DURATION,MediaStore.Video.Media.SIZE};
        try(Cursor cursor=c.getContentResolver().query(COLLECTION,columns,MediaStore.Video.Media.RELATIVE_PATH+"=? AND "+MediaStore.Video.Media.IS_PENDING+"=0",new String[]{FOLDER},MediaStore.Video.Media.DATE_ADDED+" DESC")) {
            if(cursor!=null)while(cursor.moveToNext()){Entry e=new Entry();e.uri=ContentUris.withAppendedId(COLLECTION,cursor.getLong(0));e.name=cursor.getString(1);e.duration=cursor.getLong(2);if(e.duration<=0)e.duration=duration(c,e.uri);e.size=cursor.getLong(3);files.add(e);}
        }return files;
    }
    static long duration(Context c,Uri uri) {
        MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(c,uri);return Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));}catch(Exception ignored){return 0;}finally{try{r.release();}catch(Exception ignored){}}
    }
    static long free() { return new StatFs(Environment.getExternalStorageDirectory().getPath()).getAvailableBytes(); }
}
