// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import uk.co.qvr.link.R;
import uk.co.qvr.link.Str;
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
    @Override protected void attachBaseContext(Context base){super.attachBaseContext(base);Str.init(base,"watch");Str.apply(this);}
    protected void onCreate(Bundle b){
        super.onCreate(b);root=Ui.screen(this,Str.t(R.string.recordings),true);scroll=(ScrollView)root.getParent();
        Ui.note(this,root,"Movies / QVR Watch");
        Ui.button(this,root,Str.t(R.string.refresh),v->render());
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
                        Ui.button(this,root,Str.f(R.string.retry_recovery,uri.getLastPathSegment()),v->retry(uri,false));
                        Ui.button(this,root,Str.f(R.string.discard_pending_file,uri.getLastPathSegment()),v->
                            new AlertDialog.Builder(this).setTitle(Str.t(R.string.discard_pending_recording))
                            .setMessage(Str.t(R.string.this_permanently_deletes_the_unfinished))
                            .setNegativeButton(Str.t(R.string.cancel),null).setPositiveButton(Str.t(R.string.discard),(d,n)->retry(uri,true)).show());
                    }
                    if(entries.isEmpty())Ui.note(this,root,Str.t(R.string.no_saved_recordings_yet));
                    for(Files.Entry e:entries){
                        String time=e.duration<0?Str.t(R.string.duration_unknown):Policy.elapsed(e.duration);
                        String label=e.name+"\n"+time+" · "+Str.f(R.string.mb,Str.number("%.1f",e.size/1048576.0));
                        Ui.button(this,root,label,v->new AlertDialog.Builder(this).setTitle(Str.t(R.string.recording)).setItems(new String[]{Str.t(R.string.play),Str.t(R.string.delete)},(d,n)->{if(n==0)play(e);else remove(e);}).setNegativeButton(Str.t(R.string.cancel),null).show());
                    }
                    scroll.post(()->{if(visible&&request==revision)scroll.scrollTo(0,y);});
                });
            }catch(Exception e){runOnUiThread(()->{if(visible&&request==revision)Ui.toast(this,Str.show("Cannot list recordings: "+e.getMessage()));});}
        });
    }
    private void retry(android.net.Uri uri,boolean discard){
        loader.execute(()->{
            String message=Files.recover(this,uri,discard);
            runOnUiThread(()->{if(visible){Ui.toast(this,Str.show(message));render();}});
        });
    }
    private void play(Files.Entry e){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(e.uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(ActivityNotFoundException x){Ui.toast(this,Str.t(R.string.install_a_video_player_to));}}
    private void remove(Files.Entry e){new AlertDialog.Builder(this).setTitle(Str.t(R.string.delete_recording)).setMessage(e.name+"\n"+Str.t(R.string.this_permanently_deletes_the_video)).setNegativeButton(Str.t(R.string.cancel),null).setPositiveButton(Str.t(R.string.delete),(d,n)->{try{int deleted=getContentResolver().delete(e.uri,null,null);if(deleted==0)Ui.toast(this,Str.t(R.string.recording_no_longer_exists));render();}catch(Exception x){Ui.toast(this,Str.show("Cannot delete: "+x.getMessage()));}}).show();}
}
