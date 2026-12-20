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
    protected void onCreate(Bundle b){super.onCreate(b);render();}
    private void render(){root=Ui.screen(this,"Recordings",true);Ui.note(this,root,"Movies / QVR Watch");
        new Thread(()->{try{ArrayList<Files.Entry> entries=Files.list(this);runOnUiThread(()->{if(isFinishing())return;if(entries.isEmpty())Ui.note(this,root,"No saved recordings yet");
            for(Files.Entry e:entries){String label=e.name+"\n"+Policy.elapsed(e.duration)+" · "+String.format(Locale.UK,"%.1f MB",e.size/1048576.0);
                Ui.button(this,root,label,v->new AlertDialog.Builder(this).setTitle("Recording").setItems(new String[]{"Play","Delete"},(d,n)->{if(n==0)play(e);else remove(e);}).setNegativeButton("Cancel",null).show());}
        });}catch(Exception e){runOnUiThread(()->Ui.note(this,root,"Cannot list recordings: "+e.getMessage()));}},"QVR-recordings").start();}
    private void play(Files.Entry e){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(e.uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(ActivityNotFoundException x){Ui.toast(this,"Install a video player to play this recording");}}
    private void remove(Files.Entry e){new AlertDialog.Builder(this).setTitle("Delete recording?").setMessage(e.name+"\nThis permanently deletes the video.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,n)->{try{int deleted=getContentResolver().delete(e.uri,null,null);if(deleted==0)Ui.toast(this,"Recording no longer exists");render();}catch(Exception x){Ui.toast(this,"Cannot delete: "+x.getMessage());}}).show();}
}
