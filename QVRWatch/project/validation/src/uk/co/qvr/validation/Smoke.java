// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.validation;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import uk.co.qvr.link.*;
public final class Smoke extends Instrumentation {
    private int checks;
    public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    private void check(boolean b,String name){checks++;if(!b)throw new AssertionError(name);}
    private boolean text(View v,String value){if(v instanceof TextView&&value.contentEquals(((TextView)v).getText()))return true;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(text(g.getChildAt(i),value))return true;}return false;}
    public void onStart(){Bundle result=new Bundle();Activity activity=null;try{
        String pkg=getTargetContext().getPackageName();check(pkg.equals("uk.co.qvr.watch")||pkg.equals("uk.co.qvr.watchcontrol"),"Correct target");
        PackageInfo info=getTargetContext().getPackageManager().getPackageInfo(pkg,0);check(info.applicationInfo.minSdkVersion==29,"Android 10 minimum");
        Settings defaults=new Settings();check(defaults.audio&&defaults.quality==1&&defaults.minutes==0&&!defaults.segments,"Agreed defaults");
        Settings roundtrip=new Settings(defaults.json());check(roundtrip.json().toString().equals(defaults.json().toString()),"Production Android JSON roundtrip");
        JSONObject changed=new JSONObject();changed.put("camera","1").put("quality",2).put("minutes",15).put("audio",false).put("segments",true).put("revision",9);
        Settings s=new Settings(changed);check(s.camera.equals("1")&&s.quality==2&&s.minutes==15&&!s.audio&&s.segments&&s.revision==9&&s.validate().isEmpty(),"Remote settings serialization");
        s.minutes=2;check(!s.validate().isEmpty(),"Reject unsupported duration");s.minutes=15;s.quality=20;check(!s.validate().isEmpty(),"Reject unsupported quality");
        check(Class.forName(pkg+(pkg.endsWith("watchcontrol")?".LinkService":".WatchService")).getField("instance").get(null)==null,"App is idle before the test");
        Intent i=new Intent().setClassName(pkg,pkg+".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity=startActivitySync(i);waitForIdleSync();final Activity opened=activity;
        runOnMainSync(()->{View decor=opened.getWindow().getDecorView();check(text(decor,pkg.endsWith("watchcontrol")?"QVR Watch Control":"QVR Watch"),"Launcher heading");
            // Found by its ID and compared with the wording for the language on screen, so any language passes and a wrong action does not.
            View primary=decor.findViewById(R.id.primary_action);
            check(primary instanceof Button&&primary.isShown(),"Primary control rendered");
            check(Str.t(pkg.endsWith("watchcontrol")?R.string.watch_not_connected:R.string.record).contentEquals(((Button)primary).getText()),"Primary control wording");});
        result.putString("result","PASS "+checks+" Android runtime assertions; no recording or pairing performed");finish(Activity.RESULT_OK,result);
    }catch(Throwable e){result.putString("result","FAIL after "+checks+" checks: "+e);finish(Activity.RESULT_CANCELED,result);}finally{if(activity!=null){final Activity opened=activity;runOnMainSync(()->opened.finish());}}}
}
