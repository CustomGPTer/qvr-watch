// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import uk.co.qvr.link.*;
public final class GalleryActivity extends Activity {
    private LinearLayout root;
    private ScrollView scroll;
    private boolean visible,observing;
    private int revision;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService loader=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final Runnable refresh=()->render();
    private final android.database.ContentObserver observer=new android.database.ContentObserver(main){
        public void onChange(boolean self){schedule();}
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(prefs,key)->{
        if("pendingVideos".equals(key)||"captureClosed".equals(key))schedule();
    };
    private void schedule(){if(visible){main.removeCallbacks(refresh);main.postDelayed(refresh,250);}}
    protected void onCreate(Bundle b){
        super.onCreate(b);root=Ui.screen(this,"Recordings",true);scroll=(ScrollView)root.getParent();
        Ui.note(this,root,"Movies / QVR Watch");
        Ui.button(this,root,"Refresh",v->render());
    }
    protected void onResume(){
        super.onResume();visible=true;
        try{getContentResolver().registerContentObserver(Files.COLLECTION,true,observer);observing=true;}catch(SecurityException ignored){}
        getSharedPreferences("watch",0).registerOnSharedPreferenceChangeListener(changed);
        render();
    }
    protected void onPause(){
        visible=false;revision++;
        main.removeCallbacks(refresh);
        if(observing){getContentResolver().unregisterContentObserver(observer);observing=false;}
        getSharedPreferences("watch",0).unregisterOnSharedPreferenceChangeListener(changed);
        super.onPause();
    }
    protected void onDestroy(){loader.shutdown();super.onDestroy();}
    private void render(){
        if(!visible)return;
        final int request=++revision;
        loader.execute(()->{
            try{
                ArrayList<Files.Entry> entries=Files.list(this);
                ArrayList<android.net.Uri> pending=Files.recoverable(this);
                runOnUiThread(()->{
                    if(!visible||request!=revision)return;
                    int y=scroll.getScrollY();
                    root.removeViews(3,root.getChildCount()-3);
                    for(android.net.Uri uri:pending){
                        Ui.button(this,root,"Retry recovery · "+uri.getLastPathSegment(),v->retry(uri,false));
                        Ui.button(this,root,"Discard pending file · "+uri.getLastPathSegment(),v->
                            new AlertDialog.Builder(this).setTitle("Discard pending recording?")
                            .setMessage("This permanently deletes the unfinished video. Try recovery first.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Discard",(d,n)->retry(uri,true)).show());
                    }
                    if(entries.isEmpty())Ui.note(this,root,"No saved recordings yet");
                    for(Files.Entry e:entries){
                        String time=e.duration<0?"Duration unknown":Policy.elapsed(e.duration);
                        String label=e.name+"\n"+time+" · "+String.format(Locale.UK,"%.1f MB",e.size/1048576.0);
                        Ui.button(this,root,label,v->new AlertDialog.Builder(this).setTitle("Recording").setItems(new String[]{"Play","Delete"},(d,n)->{if(n==0)play(e);else remove(e);}).setNegativeButton("Cancel",null).show());
                    }
                    scroll.post(()->{if(visible&&request==revision)scroll.scrollTo(0,y);});
                });
            }catch(Exception e){runOnUiThread(()->{if(visible&&request==revision)Ui.toast(this,"Cannot list recordings: "+e.getMessage());});}
        });
    }
    private void retry(android.net.Uri uri,boolean discard){
        loader.execute(()->{
            String message=Files.recover(this,uri,discard);
            runOnUiThread(()->{if(visible){Ui.toast(this,message);render();}});
        });
    }
    private void play(Files.Entry e){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(e.uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(ActivityNotFoundException x){Ui.toast(this,"Install a video player to play this recording");}}
    private void remove(Files.Entry e){new AlertDialog.Builder(this).setTitle("Delete recording?").setMessage(e.name+"\nThis permanently deletes the video.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,n)->{try{int deleted=getContentResolver().delete(e.uri,null,null);if(deleted==0)Ui.toast(this,"Recording no longer exists");render();}catch(Exception x){Ui.toast(this,"Cannot delete: "+x.getMessage());}}).show();}
}
