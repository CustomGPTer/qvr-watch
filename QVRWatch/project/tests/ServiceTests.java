// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import android.bluetooth.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.lang.reflect.*;
import java.util.concurrent.*;
import org.json.*;
import uk.co.qvr.link.*;
import uk.co.qvr.watchcontrol.LinkService;
public final class ServiceTests {
    static int count;
    static void check(boolean good,String what){count++;if(!good)throw new AssertionError(what);}
    static Field field(Object o,String n)throws Exception{
        Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f;
    }
    static void set(Object o,String n,Object v)throws Exception{field(o,n).set(o,v);}
    static Object invoke(Object o,String method,Object... args)throws Exception{
        for(Method m:o.getClass().getDeclaredMethods())if(m.getName().equals(method)){
            m.setAccessible(true);return m.invoke(o,args);
        }
        throw new NoSuchMethodException(method);
    }
    static WatchService capture(boolean started)throws Exception{
        WatchService s=new WatchService();WatchService.instance=s;
        Settings config=new Settings();config.segments=true;
        set(s,"settings",config);set(s,"cameras",new JSONArray());set(s,"work",new Handler());
        set(s,"alive",true);set(s,"recording",started);set(s,"starting",!started);
        set(s,"capture","clip1");set(s,"recorder",new MediaRecorder());set(s,"uri",Files.create(s));
        return s;
    }
    static JSONObject remoteStop(WatchService s,String token)throws Exception{
        s.getSharedPreferences("watch",0).edit().putString("phone","A").apply();
        BluetoothSocket peer=new BluetoothSocket(new BluetoothDevice("A"));
        set(s,"peerAddress","A");set(s,"peer",peer);set(s,"remote",true);
        JSONObject request=new JSONObject().put("op","stop").put("id","r1").put("v",1).put("capture",token);
        invoke(s,"command",peer,request.toString());
        ExecutorService writer=(ExecutorService)field(s,"writer").get(s);
        writer.shutdown();check(writer.awaitTermination(2,TimeUnit.SECONDS),"Stop response sent");
        for(String line:peer.out.toString("UTF-8").split("\n")){
            JSONObject packet=new JSONObject(line);
            if("ack".equals(packet.optString("type")))return packet;
        }
        throw new AssertionError("Missing acknowledgement");
    }
    static void watch()throws Exception{
        WatchService s=capture(false);
        check(Files.recoverable(s).isEmpty(),"Active capture not recoverable");
        check(invoke(s,"stopRecording","",false)==Policy.Result.CANCELLED,"Local startup cancel");
        check(s.resolver.deleted==1&&s.resolver.published==0,"Only abandoned startup removed");
        check(s.stopped,"Unarmed service retires");
        s=capture(false);
        JSONObject ack=remoteStop(s,"clip1");
        check(!ack.getBoolean("ok")&&ack.getString("result").equals("CANCELLED"),"Phone startup cancelled");
        check(!s.stopped,"Armed watcher stays alive");
        s=capture(true);s.resolver.fail=true;
        ack=remoteStop(s,"clip1");
        check(!ack.getBoolean("ok")&&ack.getString("result").equals("PENDING"),"Failed publication ACK");
        check(WatchService.status().getString("result").equals("PENDING"),"Status agrees with ACK");
        Uri pending=Files.recoverable(s).get(0);
        s.resolver.fail=false;
        Files.recover(s);
        check(Files.needsRecovery(s,pending)&&s.resolver.deleted==0,"Transient metadata error preserves video");
        MediaMetadataRetriever.value="0";
        Files.recover(s);
        check(Files.needsRecovery(s,pending)&&s.resolver.deleted==0,"Invalid duration requires explicit discard");
        Uri another=Files.create(s);
        check(!Files.recoverable(s).contains(another),"New capture remains protected");
        check(Files.finish(s,another,true,true),"Recoverable video does not prevent new saves");
        MediaMetadataRetriever.value="14000";Files.recover(s);
        check(!Files.needsRecovery(s,pending)&&s.resolver.published==2,"Successful retry publishes pending video");
        s=capture(true);invoke(s,"stopRecording","Time limit reached",true);
        check(!s.stopped&&WatchService.status().getBoolean("starting"),"Continuous busy state between clips");
        Handler queue=(Handler)field(s,"work").get(s);
        check(invoke(s,"stopRecording","",false)==Policy.Result.STOPPED,"Explicit Stop in gap");
        queue.queued.run();
        check(s.stopped&&WatchService.status().getString("result").equals("STOPPED"),"Cancelled callback stays cancelled");
        s=capture(true);invoke(s,"stopRecording","Time limit reached",true);
        ack=remoteStop(s,"clip1");((Handler)field(s,"work").get(s)).queued.run();
        check(ack.getString("result").equals("STOPPED")&&!WatchService.status().getBoolean("starting"),"Phone Stop in gap");
        s=capture(true);invoke(s,"stopRecording","Time limit reached",true);
        StatFs.bytes=1;((Handler)field(s,"work").get(s)).queued.run();StatFs.bytes=1000000000;
        check(s.stopped&&WatchService.status().getString("message").contains("250 MB"),"Low-space rollover retires service and preserves reason");
        s=capture(true);ack=remoteStop(s,"different");
        check(!ack.getBoolean("ok")&&WatchService.status().getBoolean("recording"),"Stale stop cannot finish new capture");
        invoke(s,"stopRecording","",false);
        s=capture(true);ack=remoteStop(s,"clip1");
        check(ack.getBoolean("ok")&&ack.getString("result").equals("SAVED")&&s.resolver.published==1,"Successful remote save");
    }
    static void control()throws Exception{
        LinkService link=new LinkService();LinkService.instance=link;link.manager=new BluetoothManager();
        set(link,"alive",true);set(link,"address","A");
        link.getSharedPreferences("control",0).edit().putString("watch","A").apply();
        Throwable[] error={null};
        Thread t=new Thread(()->{try{invoke(link,"connect",0L,"A");}catch(Throwable e){error[0]=e;}});
        t.start();check(BluetoothDevice.entering.await(2,TimeUnit.SECONDS),"Watch A paused before socket creation");
        LinkService.select(link,"B");BluetoothDevice.resume.countDown();t.join(3000);
        check(!t.isAlive()&&error[0]==null,"Stale thread exited");
        BluetoothSocket a=BluetoothDevice.attempt;
        check(a.closed&&!a.connected&&!LinkService.view().fresh,"No status from A accepted");
        check(!link.command("start",null,LinkService.view()).isEmpty()&&a.out.size()==0,"No outgoing Start to A");
        BluetoothSocket b=new BluetoothSocket(new BluetoothDevice("B"));b.connect();
        set(link,"socket",b);set(link,"address","B");set(link,"identity","one");set(link,"connected",true);
        check(!LinkService.view().fresh,"No recording controls before first status");
        set(link,"lastSeen",9600L);LinkService.ViewState old=LinkService.view();
        check(old.fresh,"Confirmed B status accepted");
        set(link,"identity","two");
        check(!link.command("settings",new JSONObject(),old).isEmpty(),"Stale settings dialog rejected");
        check(link.command("start",null,LinkService.view()).isEmpty(),"Command to freshly confirmed B");
        ExecutorService writer=(ExecutorService)field(link,"writer").get(link);
        writer.shutdown();writer.awaitTermination(2,TimeUnit.SECONDS);
        check(a.out.size()==0&&b.out.toString("UTF-8").contains("start"),"Only B received Start");
    }
    public static void main(String[] args)throws Exception{
        watch();control();System.out.println("PASS: "+count+" compiled service and MediaStore checks with Android test doubles");
    }
}
