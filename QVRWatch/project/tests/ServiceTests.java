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
        MediaMetadataRetriever.value=null;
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
        MediaMetadataRetriever.value="14000";
        Uri another=Files.create(s);
        check(!Files.recoverable(s).contains(another),"New capture remains protected");
        check(Files.finish(s,another,true),"Recoverable video does not prevent new saves");
        Files.recover(s);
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
    static LinkService linked(String message)throws Exception{
        LinkService link=new LinkService();LinkService.instance=link;link.manager=new BluetoothManager();
        link.getSharedPreferences("control",0).edit().putString("watch","B").apply();
        BluetoothSocket b=new BluetoothSocket(new BluetoothDevice("B"));b.connect();
        set(link,"alive",true);set(link,"socket",b);set(link,"address","B");set(link,"identity","one");set(link,"connected",true);
        set(link,"message",message);set(link,"pending","r");set(link,"lastResult","Sending…");set(link,"pendingSince",-5000L);
        return link;
    }
    static Object get(Object o,String n)throws Exception{return field(o,n).get(o);}
    /** Storage running out while recording, put right in 1.0.5-beta5: the watch ends the clip, never the recorder. */
    static void storage()throws Exception{
        MediaMetadataRetriever.value="14000";long limit=Policy.RESERVE+Policy.HEADROOM;
        WatchService s=capture(true);Runnable tick=(Runnable)get(s,"tick");
        StatFs.bytes=limit+1;tick.run();
        check(WatchService.status().getBoolean("recording"),"Recording goes on while there is room to finish the clip");
        StatFs.bytes=900000000;tick.run();
        check(WatchService.status().getBoolean("recording"),"Space freed while recording does not end it");
        StatFs.bytes=limit;tick.run();
        check(!WatchService.status().getBoolean("recording")&&WatchService.status().getString("result").equals("SAVED")
            &&WatchService.status().getString("message").contains("250 MB")&&s.resolver.published==1,"Low storage ends and saves the clip");
        for(long free:new long[]{limit+1,1000000000L,7999999999L}){StatFs.bytes=free;check(Files.capacity()>free,"The recorder's own limit is past all free space");}
        StatFs.bytes=1000000000;
    }
    /** One case for each fault put right in 1.0.4-beta4. */
    static void corrections()throws Exception{
        MediaMetadataRetriever.value="14000";
        // A disconnect during a status update.
        final WatchService busy=capture(true);
        final BluetoothSocket on=new BluetoothSocket(new BluetoothDevice("A"));on.connect();
        final java.util.concurrent.atomic.AtomicBoolean go=new java.util.concurrent.atomic.AtomicBoolean(true);
        final Field peer=field(busy,"peer");
        Thread toggle=new Thread(()->{try{while(go.get()){peer.set(busy,on);peer.set(busy,null);}}catch(Exception e){throw new RuntimeException(e);}});
        toggle.start();
        try{for(int i=0;i<60000;i++)invoke(busy,"publish");}finally{go.set(false);toggle.join();}
        check(true,"Losing the phone during a status update is harmless");
        invoke(busy,"stopRecording","",false);
        // Damaged settings.
        WatchService s=new WatchService();
        check(Settings.load(s).audio&&!Settings.load(s).damaged,"A new install keeps the defaults");
        for(String stored:new String[]{"{\"audio\":false,\"minutes\":1","{}","","{\"camera\":\"0\",\"quality\":1,\"minutes\":0,\"segments\":false,\"revision\":2}",
                "{\"camera\":\"0\",\"quality\":999,\"minutes\":-1,\"audio\":true,\"segments\":false,\"revision\":2}",
                "{\"camera\":\"0\",\"quality\":1,\"minutes\":\"0\",\"audio\":\"true\",\"segments\":false,\"revision\":2}"}){
            s.getSharedPreferences("watch",0).edit().putString("settings",stored).apply();
            Settings damaged=Settings.load(s);
            check(damaged.damaged&&!damaged.audio&&damaged.validate().isEmpty(),"Damaged settings stay silent: "+stored);
            check(stored.contains("\"minutes\":0,")||damaged.minutes>0,"Damaged settings keep a time limit: "+stored);
        }
        Settings good=new Settings();good.camera="1";good.audio=false;good.minutes=5;good.revision=7;
        check(good.save(s)&&Settings.load(s).json().toString().equals(good.json().toString()),"Saved settings read back unchanged");
        s.memory.full=true;Settings refused=new Settings(good.json());refused.audio=true;
        check(!refused.save(s)&&!Settings.load(s).audio,"A refused write is reported and leaves the old settings");s.memory.full=false;
        s=capture(false);Settings broken=new Settings();broken.damaged=true;set(s,"settings",broken);
        invoke(s,"beginClip");
        check(!WatchService.status().getBoolean("starting")&&WatchService.status().getString("message").equals(Settings.DAMAGED),"Nothing records on damaged settings");
        // An empty clip after a clean stop.
        MediaMetadataRetriever.value="0";s=capture(true);JSONObject ack=remoteStop(s,"clip1");
        check(!ack.getBoolean("ok")&&ack.getString("result").equals("PENDING")&&s.resolver.published==0,"A clip with no length is never reported as saved");
        // Its recovery reaches both screens, and only for that clip.
        final Uri empty=Files.recoverable(s).get(0);MediaMetadataRetriever.value="14000";
        Handler work=new Handler(){public boolean post(Runnable r){r.run();return true;}};set(s,"work",work);
        WatchService.settled(Uri.parse("content://video/other"),"Saved");
        check(WatchService.status().getString("result").equals("PENDING"),"Recovering another clip leaves this result alone");
        WatchService.settled(empty,Files.recover(s,empty,false));
        check(WatchService.status().getString("result").equals("SAVED")&&WatchService.status().getString("message").equals("Saved"),"Recovered clip is shown as saved");
        // A timed clip that cannot be finished: kept, and the recording goes on.
        MediaMetadataRetriever.value="0";s=capture(true);invoke(s,"stopRecording","Time limit reached",true);
        check(WatchService.status().getBoolean("starting")&&WatchService.status().getString("message").equals("Pending recovery · starting next clip"),"An unfinished timed clip does not end the recording");
        check(Files.recoverable(s).size()==1&&s.resolver.deleted==0&&s.resolver.published==0,"The unfinished clip is kept");
        MediaMetadataRetriever.value="14000";set(s,"rotating",false);set(s,"recording",true);set(s,"uri",Files.create(s));set(s,"recorder",new MediaRecorder());invoke(s,"stopRecording","",false);
        check(WatchService.status().getString("result").equals("SAVED")&&WatchService.status().getString("message").endsWith("open Recordings"),"The last result still points to the unfinished clip");
        // Recorder cleanup.
        s=capture(true);MediaRecorder.released=0;
        set(s,"recorder",new MediaRecorder(){public void stop(){throw new IllegalStateException();}public void reset(){throw new IllegalStateException();}});
        invoke(s,"stopRecording","",false);check(MediaRecorder.released==1,"Recorder released once even when stop fails");
        // An old clip being checked while a new one stops.
        s=capture(true);s.resolver.fail=true;invoke(s,"stopRecording","",false);s.resolver.fail=false;
        final Uri old=Files.recoverable(s).get(0);final CountDownLatch in=new CountDownLatch(1),out=new CountDownLatch(1);
        final int used=s.resolver.serial;
        s.resolver=new android.content.ContentResolver(){
            {serial=used;}
            public android.database.Cursor query(Uri u,String[] c,String w,String[] g,String o){
                if(u.equals(old)){in.countDown();try{out.await();}catch(InterruptedException e){throw new RuntimeException(e);}}
                return super.query(u,c,w,g,o);
            }
        };
        final WatchService slow=s;set(s,"uri",Files.create(s));set(s,"recording",true);set(s,"recorder",new MediaRecorder());
        final String[] first={null};Thread checking=new Thread(()->first[0]=Files.recover(slow,old,false));checking.start();
        check(in.await(2,TimeUnit.SECONDS),"Old clip being checked");
        check(Files.recover(s,old,false).startsWith("Recording changed"),"The same clip is not recovered twice at once");
        Thread stopping=new Thread(()->{try{invoke(slow,"stopRecording","",false);}catch(Exception e){throw new RuntimeException(e);}});stopping.start();stopping.join(3000);
        check(!stopping.isAlive()&&WatchService.status().getString("result").equals("SAVED"),"New clip saves without waiting for the old one");
        out.countDown();checking.join(3000);check("Saved".equals(first[0])&&s.resolver.published==2,"Old clip then saved once");
        // A Stop while the camera holds the worker.
        s=capture(false);invoke(s,"publish");int token=(Integer)get(s,"generation");invoke(s,"abandon",token,"Cancelled before recording started");
        check(WatchService.status().getBoolean("stopping")&&WatchService.status().getString("message").startsWith("Cancelled"),"Stop is shown while the camera is stuck");
        check(invoke(s,"stopRecording","",false)==Policy.Result.CANCELLED&&!WatchService.status().getBoolean("stopping"),"Late camera return is cleared up");
        // A replaced phone.
        s=capture(true);BluetoothSocket before=new BluetoothSocket(new BluetoothDevice("A"));before.connect();
        set(s,"peer",before);set(s,"peerAddress","A");set(s,"remote",true);s.getSharedPreferences("watch",0).edit().putString("phone","B").apply();
        invoke(s,"publish");ExecutorService writer=(ExecutorService)get(s,"writer");writer.shutdown();writer.awaitTermination(2,TimeUnit.SECONDS);
        check(before.out.size()==0&&before.closed,"A replaced phone gets no more status");
        invoke(s,"stopRecording","",false);
        // Bad status from the watch.
        String cameras="\"cameras\":[{\"id\":\"0\",\"label\":\"Camera 1 (front)\"}]",rest="\"recording\":false,\"starting\":false,\"elapsed\":0,\"battery\":50,\"free\":1,\"message\":\"Ready\",\"settings\":"+new Settings().json();
        check(Status.valid(new JSONObject("{"+rest+","+cameras+"}")),"Whole status accepted, including one from an older watch");
        check(Status.valid(new JSONObject("{"+rest+",\"cameras\":[]}")),"A watch with no camera is still a whole status");
        for(String bad:new String[]{"{"+rest+"}","{"+rest+",\"cameras\":[null]}","{"+rest+",\"cameras\":[{\"id\":0,\"label\":\"x\"}]}","{"+cameras+"}",
                "{"+rest.replace("\"audio\":true","\"audio\":\"yes\"")+","+cameras+"}","{"+rest.replace("\"recording\":false,","")+","+cameras+"}"})
            check(!Status.valid(new JSONObject(bad)),"Incomplete status refused: "+bad);
        // Lost link wording.
        LinkService link=linked("Connected");set(link,"confirmed","Saved · B");set(link,"lastSeen",9900L);
        check(LinkService.view().device.equals("Saved · B"),"Device name kept apart from the wording");
        ((Runnable)get(link,"check")).run();LinkService.ViewState view=LinkService.view();
        check(!view.waiting&&!view.fresh&&!view.connection.equals("Connected")&&view.result.startsWith("No acknowledgement"),"Overdue reply never leaves Connected on screen");
        link=linked("Connected");set(link,"connectedAt",-5000L);((Runnable)get(link,"check")).run();view=LinkService.view();
        check(!view.waiting&&view.connection.startsWith("Watch status timed out")&&view.result.startsWith("No acknowledgement"),"Lost status never leaves Sending on screen");
        // System messages.
        check(Str.tidy("java.io.IOException: open failed at content://media/external/1 ENOSPC").equals("open failed at ENOSPC"),"Addresses and class names are left out");
        check(Str.because(new RuntimeException("prepare failed")).equals(": prepare failed")&&Str.because(new RuntimeException()).isEmpty(),"A useful reason is kept");
    }
    public static void main(String[] args)throws Exception{
        // Services under test keep a writer thread, so the result is given with an explicit exit.
        try{watch();storage();control();corrections();}catch(Throwable e){e.printStackTrace();System.exit(1);}
        System.out.println("PASS: "+count+" compiled service and MediaStore checks with Android test doubles");System.exit(0);
    }
}
