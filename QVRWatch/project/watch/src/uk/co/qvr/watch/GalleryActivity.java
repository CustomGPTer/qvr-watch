// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import uk.co.qvr.link.R;
import uk.co.qvr.link.Str;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.*;
import uk.co.qvr.link.*;
public final class GalleryActivity extends Activity {
    private LinearLayout root;
    private ScrollView scroll;
    private TextView problem;
    private volatile boolean visible;
    private boolean observing,loading,again;
    private final HashSet<android.net.Uri> deleting=new HashSet<>();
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
        problem=Ui.text(this,"",12);problem.setVisibility(View.GONE);root.addView(problem);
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
    /** One scan runs at a time. Any number of refreshes asked for meanwhile become a single one after it. */
    private void render(){
        if(!visible)return;
        if(loading){again=true;return;}
        loading=true;
        final int request=++revision;
        loader.execute(()->{
            ArrayList<Files.Entry> entries=null;ArrayList<android.net.Uri> pending=null;String failure="";
            try{
                entries=Files.list(this,()->visible);
                pending=Files.recoverable(this);
            }catch(Exception e){entries=null;failure="Cannot list recordings"+Str.because(e);}
            final ArrayList<Files.Entry> found=entries;final ArrayList<android.net.Uri> unfinished=pending;final String error=failure;
            runOnUiThread(()->{
                loading=false;
                if(visible&&request==revision){
                    // After a failed read the last good list stays, with a note that it may be out of date.
                    problem.setText(Str.show(error));problem.setVisibility(found==null?View.VISIBLE:View.GONE);
                    if(found!=null)show(found,unfinished);
                }
                if(again){again=false;render();}
            });
        });
    }
    private void show(ArrayList<Files.Entry> entries,ArrayList<android.net.Uri> pending){
        int y=scroll.getScrollY();
        root.removeViews(4,root.getChildCount()-4);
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
            String label=e.name+"\n"+time+" · "+Str.f(R.string.mb,Str.number("%.1f",e.size/1e6));
            Ui.button(this,root,label,v->new AlertDialog.Builder(this).setTitle(Str.t(R.string.recording)).setItems(new String[]{Str.t(R.string.play),Str.t(R.string.delete)},(d,n)->{if(n==0)play(e);else remove(e);}).setNegativeButton(Str.t(R.string.cancel),null).show());
        }
        final int request=revision;
        scroll.post(()->{if(visible&&request==revision)scroll.scrollTo(0,y);});
    }
    private void retry(android.net.Uri uri,boolean discard){
        loader.execute(()->{
            String message=Files.recover(this,uri,discard);
            WatchService.settled(uri,message);
            runOnUiThread(()->{if(visible){Ui.toast(this,Str.show(message));render();}});
        });
    }
    private void play(Files.Entry e){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(e.uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(ActivityNotFoundException x){Ui.toast(this,Str.t(R.string.install_a_video_player_to));}}
    private void remove(Files.Entry e){
        new AlertDialog.Builder(this).setTitle(Str.t(R.string.delete_recording)).setMessage(e.name+"\n"+Str.t(R.string.this_permanently_deletes_the_video))
            .setNegativeButton(Str.t(R.string.cancel),null).setPositiveButton(Str.t(R.string.delete),(d,n)->delete(e.uri)).show();
    }
    /** Deleting waits for the storage, so it is done away from the screen, once for each video. */
    private void delete(android.net.Uri uri){
        if(!deleting.add(uri))return;
        loader.execute(()->{
            String message="";
            try{if(getContentResolver().delete(uri,null,null)==0)message=Str.t(R.string.recording_no_longer_exists);}
            catch(Exception x){message=Str.show("Cannot delete"+Str.because(x));}
            final String result=message;
            runOnUiThread(()->{deleting.remove(uri);if(visible){if(!result.isEmpty())Ui.toast(this,result);render();}});
        });
    }
}
