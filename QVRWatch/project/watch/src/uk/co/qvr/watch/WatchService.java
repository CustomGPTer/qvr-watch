// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import uk.co.qvr.link.Str;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.*;
import android.hardware.camera2.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.util.Range;
import android.view.Surface;
import org.json.*;
import java.io.*;
import java.util.*;
import uk.co.qvr.link.*;

public final class WatchService extends Service {
    public static volatile WatchService instance;
    private static volatile String snapshot="{}";
    private HandlerThread thread; private Handler work;
    private volatile Settings settings;private JSONArray cameras;
    private CameraDevice camera;private CameraCaptureSession session;private MediaRecorder recorder;
    private ParcelFileDescriptor file;private Uri uri;private PowerManager.WakeLock wake;
    private volatile BluetoothServerSocket server;private volatile BluetoothSocket peer;
    private volatile boolean alive,remote;private volatile int listenerGeneration=0;
    private volatile String peerAddress="";
    private volatile boolean starting,recording,rotating,microphone;
    private volatile String capture="",outcome="";
    private ArrayList<Cameras.Profile> options;
    private int index;
    private int lastCommand;
    private boolean busy(){return recording||starting||rotating;}
    private void retire(){if(alive&&!remote&&!busy())stopSelf(lastCommand);}
    private volatile boolean promoted;
    private volatile long started;private int generation;private volatile String message="Ready",resolution="";
    private int battery=-1;private long free;
    private final LinkedHashMap<String,String> replies=new LinkedHashMap<String,String>();
    public static JSONObject status() { try{return new JSONObject(snapshot);}catch(Exception e){return new JSONObject();} }
    public void onCreate() {
        super.onCreate();Str.init(this,"watch");snapshot="{}";instance=this;alive=true;
        thread=new HandlerThread("QVR-watch");thread.start();work=new Handler(thread.getLooper());
        NotificationChannel ch=new NotificationChannel("watch","QVR Watch",NotificationManager.IMPORTANCE_LOW);ch.setSound(null,null);ch.enableVibration(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        settings=Settings.load(this);cameras=Cameras.list(this);
        if(!Cameras.contains(cameras,settings.camera)&&cameras.length()>0){settings.camera=cameras.optJSONObject(0).optString("id");settings.revision++;settings.save(this);}
        work.post(()->{Files.recover(this);publish();work.post(tick);});
    }
    public int onStartCommand(Intent intent,int flags,int id) {
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        String action=intent.getStringExtra("action");if(action==null)action="arm";
        boolean needsForeground=!promoted||!"stop".equals(action)&&!"disable_remote".equals(action);
        if(needsForeground)try {
            foreground(settings.audio,intent.getBooleanExtra("remote",false)||remote);
        }catch(Exception e){
            message="Open QVR Watch and approve camera and requested permissions";
            if(!promoted)stopSelf(id);
            work.post(this::publish);
            return START_NOT_STICKY;
        }
        final String command=action;
        final boolean enable=intent.getBooleanExtra("remote",false);
        final String requestedPhone=intent.getStringExtra("phone");
        final String expected=intent.getStringExtra("capture");
        work.post(()->{
            if(!alive)return;
            lastCommand=id;
            if(enable){if(requestedPhone!=null&&!requestedPhone.equals(peerAddress)){peerAddress=requestedPhone;listenerGeneration++;closeBluetooth();}
                remote=true;peerAddress=getSharedPreferences("watch",0).getString("phone",peerAddress);startListener();}
            if("start".equals(command)&&(expected==null||capture.equals(expected)))startRecording();
            else if("stop".equals(command)&&busy()&&(expected==null||capture.equals(expected)))stopRecording("",false);
            else if("disable_remote".equals(command)){remote=false;listenerGeneration++;closeBluetooth();message="Phone control disabled";}
            publish();
            retire();
        });
        return START_NOT_STICKY;
    }
    private void foreground(boolean audio,boolean enable){
        int types=ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
        boolean mic=audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;
        if(mic)types|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        if(enable&&Build.VERSION.SDK_INT>=34)types|=ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
        startForeground(1,notification(),types);
        microphone=mic;promoted=true;
    }
    private Notification notification() {
        Intent open=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,WatchService.class).putExtra("action","stop").putExtra("capture",capture).setData(Uri.parse("qvr:stop/"+capture));
        PendingIntent end=PendingIntent.getService(this,2,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent off=new Intent(this,WatchService.class).putExtra("action","disable_remote");
        PendingIntent disable=PendingIntent.getService(this,3,off,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,"watch").setSmallIcon(uk.co.qvr.watch.R.drawable.ic_record).setContentTitle("QVR Watch").setContentText(Str.show(recording?"Recording · "+Policy.elapsed(SystemClock.elapsedRealtime()-started):rotating?"Starting next clip":starting?"Starting recording":remote?"Phone control ready":message)).setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).setDefaults(0).setVisibility(Notification.VISIBILITY_PUBLIC);
        if(busy())b.addAction(new Notification.Action.Builder(null,Str.show("Stop"),end).build());
        if(remote)b.addAction(new Notification.Action.Builder(null,Str.show("Disable phone control"),disable).build());return b.build();
    }
    private void publish() {
        battery=battery();try{free=Files.free();}catch(Exception e){free=0;}
        JSONObject s=new JSONObject();long now=SystemClock.elapsedRealtime();
        try{s.put("v",Wire.VERSION).put("type","status").put("state",recording?"recording":rotating?"rotating":starting?"starting":"idle").put("recording",recording).put("starting",starting||rotating).put("capture",capture).put("result",outcome).put("sampled",now).put("armed",remote).put("connected",peer!=null&&peer.isConnected()).put("settings",settings.json()).put("cameras",cameras).put("battery",battery).put("free",free).put("elapsed",recording?now-started:0).put("message",message).put("resolution",resolution);}catch(JSONException ignored){}
        if(instance==this||instance==null)snapshot=s.toString();
        if(alive&&promoted){try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(1,notification());}catch(Exception ignored){} }
        BluetoothSocket p=peer;if(p!=null)send(p,s.toString());
    }
    private int battery() { Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b==null)return -1;int level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,100);return level<0||scale<=0?-1:(int)(100L*level/scale); }
    private final Runnable tick=new Runnable(){public void run(){if(!alive)return;
        if(busy()){String blocked=Policy.blockReason(safeFree(),battery());if(!blocked.isEmpty())stopRecording(blocked,false);}
        publish();work.postDelayed(this,2000);
    }};
    private long safeFree(){try{return Files.free();}catch(Exception e){return 0;}}
    private void startRecording(){
        if(busy()||!alive)return;
        capture=UUID.randomUUID().toString();
        beginClip();
    }
    private void beginClip(){
        rotating=false;starting=true;outcome="";resolution="";options=null;index=0;
        String blocked=Policy.blockReason(safeFree(),battery());
        if(!blocked.isEmpty()){stopRecording(blocked,false);return;}
        try{
            if(cameras.length()==0)throw new IOException("No video camera available");
            if(!Cameras.contains(cameras,settings.camera))throw new IOException("Selected camera unavailable");
            if(settings.audio&&(!microphone||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED))
                throw new IOException("Approve microphone access in watch Settings or turn sound off");
            CameraManager manager=(CameraManager)getSystemService(CAMERA_SERVICE);
            options=Cameras.profiles(manager.getCameraCharacteristics(settings.camera),settings.quality);
            attempt();
        }catch(Exception e){fail("Cannot start recording",e);}
    }
    private void attempt(){
        String reason=Policy.blockReason(safeFree(),battery());
        if(!reason.isEmpty()){stopRecording(reason,false);return;}
        final int token=++generation;
        Cameras.Profile profile=options.get(index);
        resolution=profile.label();
        message=index==0?"Starting":"Trying "+resolution;
        publish();
        try {
            PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
            wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,getPackageName()+":recording");wake.acquire();
            CameraManager manager=(CameraManager)getSystemService(CAMERA_SERVICE);
            CameraCharacteristics ch=manager.getCameraCharacteristics(settings.camera);
            uri=Files.create(this);file=getContentResolver().openFileDescriptor(uri,"rw");if(file==null)throw new IOException("Cannot open recording file");
            recorder=new MediaRecorder();if(settings.audio)recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setOutputFile(file.getFileDescriptor());recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);recorder.setVideoSize(profile.w,profile.h);recorder.setVideoFrameRate(profile.rate);
            recorder.setVideoEncodingBitRate(profile.bitrate);
            if(settings.audio){recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioSamplingRate(44100);recorder.setAudioEncodingBitRate(96000);}
            recorder.setOrientationHint(Cameras.orientation(this,ch));
            long fileBudget=Policy.budget(safeFree());if(fileBudget<=0)throw new IOException("Storage filled while starting");recorder.setMaxFileSize(fileBudget);if(settings.minutes>0)recorder.setMaxDuration(settings.minutes*60000);
            recorder.setOnInfoListener((mr,what,extra)->work.post(()->{
                if(token!=generation)return;
                if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)stopRecording("Time limit reached",true);
                else if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED){stopRecording("Storage limit reached",false);}
            }));
            recorder.setOnErrorListener((mr,what,extra)->work.post(()->{if(token==generation)fail("Recorder error "+what,null);}));
            recorder.prepare();
            work.postDelayed(()->{if(token==generation&&starting)fail("Camera took too long to start",null);},15000);
            manager.openCamera(settings.camera,new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice c){if(token!=generation||!alive){c.close();return;}camera=c;
                    try{Surface surface=recorder.getSurface();CaptureRequest.Builder req=c.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);req.addTarget(surface);req.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,profile.range);
                        c.createCaptureSession(Collections.singletonList(surface),new CameraCaptureSession.StateCallback(){
                            public void onConfigured(CameraCaptureSession s){if(token!=generation||!alive){s.close();return;}session=s;
                                try{s.setRepeatingRequest(req.build(),null,work);recorder.start();recording=true;starting=false;started=SystemClock.elapsedRealtime();message="Recording";publish();}
                                catch(Exception e){fail("Cannot start recorder",e);}}
                            public void onConfigureFailed(CameraCaptureSession s){if(token==generation)fail("Camera setup failed",null);s.close();}
                        },work);
                    }catch(Exception e){fail("Cannot configure camera",e);}}
                public void onDisconnected(CameraDevice c){c.close();if(token==generation)fail("Camera disconnected",null);}
                public void onError(CameraDevice c,int error){c.close();if(token==generation)fail("Camera error "+error,null);}
            },work);
        }catch(Exception e){fail("Cannot start recording",e);}
    }
    private void fail(String prefix,Exception e){
        if(alive&&starting&&options!=null&&index+1<options.size()){
            int retry=++generation;
            releaseCapture(false);
            index++;
            message="Trying another camera setting";publish();
            work.postDelayed(()->{if(alive&&retry==generation&&starting)attempt();},300);
            return;
        }
        stopRecording(prefix+(e!=null&&e.getMessage()!=null?": "+e.getMessage():""),false);
    }
    private boolean releaseCapture(boolean had){
        boolean valid=false;
        if(session!=null){try{session.stopRepeating();session.abortCaptures();}catch(Exception ignored){}try{session.close();}catch(Exception ignored){}session=null;}
        if(recorder!=null){if(had)try{recorder.stop();valid=true;}catch(Exception ignored){}
            try{recorder.reset();recorder.release();}catch(Exception ignored){}recorder=null;}
        if(camera!=null){try{camera.close();}catch(Exception ignored){}camera=null;}
        if(file!=null){try{file.close();}catch(Exception ignored){}file=null;}
        if(uri!=null){valid=Files.finish(this,uri,had,valid);uri=null;}
        else valid=false;
        if(wake!=null){if(wake.isHeld())wake.release();wake=null;}
        return valid;
    }
    private Policy.Result stopRecording(String reason,boolean timed){
        if(!busy()&&uri==null)return Policy.Result.IDLE;
        boolean had=recording,wasStarting=starting,between=rotating;
        int restart=++generation;
        Uri completed=uri;
        boolean valid=releaseCapture(had);
        boolean recovery=Files.needsRecovery(this,completed);
        Policy.Result result=Policy.result(had,wasStarting,between,valid,recovery);
        if(wasStarting&&!reason.isEmpty()&&!recovery)result=Policy.Result.FAILED;
        String blocked=timed&&settings.segments?Policy.blockReason(safeFree(),battery()):"";
        rotating=alive&&valid&&Policy.rotate(timed,settings.segments,blocked);
        recording=false;starting=false;
        outcome=result.name();
        message=wasStarting&&!reason.isEmpty()&&!recovery?reason:result.text;
        if(!blocked.isEmpty())message+=" · "+blocked;
        else if(!wasStarting&&!reason.isEmpty())message+=" · "+reason;
        if(rotating)message="Saved · starting next clip";
        publish();
        if(rotating){
            work.postDelayed(()->{
                if(alive&&generation==restart&&rotating)beginClip();
            },400);
        }else retire();
        return result;
    }
    public void localSettings(Settings next,java.util.function.Consumer<String> reply){work.post(()->{String error=update(next,true);publish();new Handler(Looper.getMainLooper()).post(()->reply.accept(error));});}
    private String update(Settings next,boolean local) {
        if(busy())return "Stop recording before changing settings";
        if(next.revision!=settings.revision)return "Settings changed; reopen Settings and try again";
        String error=next.validate();if(!error.isEmpty())return error;
        if(!Cameras.contains(cameras,next.camera))return "Camera unavailable";
        if(next.audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return "Approve microphone permission on the watch first";
        if(next.audio&&!microphone){
            if(!local)return "Enable sound in Settings on the watch first";
            try{foreground(true,remote);}catch(Exception e){return "Open the watch app to enable sound";}
        }
        next.revision++;settings=next;settings.save(this);message="Settings saved";return "";
    }
    private synchronized void closeBluetooth() {try{if(server!=null)server.close();}catch(Exception ignored){}server=null;try{if(peer!=null)peer.close();}catch(Exception ignored){}peer=null;}
    private Thread listener;
    private void startListener(){if(listener!=null&&listener.isAlive())return;final int listenerToken=listenerGeneration;listener=new Thread(()->{
        while(alive&&remote&&listenerToken==listenerGeneration){
            try{BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter adapter=manager.getAdapter();if(adapter==null||!adapter.isEnabled())throw new IOException("Enable Bluetooth on the watch");
                server=adapter.listenUsingRfcommWithServiceRecord("QVR Watch",Wire.SERVICE);
                while(alive&&remote&&listenerToken==listenerGeneration){BluetoothSocket socket=server.accept();
                    String address=socket.getRemoteDevice().getAddress();if(peerAddress.isEmpty()||!peerAddress.equals(address)||socket.getRemoteDevice().getBondState()!=BluetoothDevice.BOND_BONDED){socket.close();continue;}
                    synchronized(this){
                        if(!alive||!remote||listenerToken!=listenerGeneration||!peerAddress.equals(address)){
                            socket.close();break;
                        }
                        peer=socket;
                    }
                    work.post(()->{
                        if(peer!=socket||!remote)return;
                        if(!busy()&&outcome.isEmpty())message="Phone connected";
                        publish();
                    });
                    try{InputStream in=socket.getInputStream();String line;while(alive&&remote&&(line=Wire.read(in))!=null){final String packet=line;work.post(()->command(socket,packet));}}
                    finally{if(peer==socket)peer=null;try{socket.close();}catch(Exception ignored){}work.post(()->{if(alive&&remote&&listenerToken==listenerGeneration){if(!busy()&&outcome.isEmpty())message="Phone disconnected · recording controls ready";publish();}});}
                }
            }catch(Exception e){if(alive&&remote){work.post(()->{if(remote&&listenerToken==listenerGeneration&&!busy()&&outcome.isEmpty())message="Bluetooth: "+e.getMessage();publish();});}}
            finally{try{if(server!=null)server.close();}catch(Exception ignored){}server=null;}
            if(alive&&remote)try{Thread.sleep(3000);}catch(InterruptedException ignored){}
        }
        work.post(()->{listener=null;if(alive&&remote)startListener();});
    },"QVR-Bluetooth-listener");listener.start();}
    private void command(BluetoothSocket socket,String packet) {
        if(socket!=peer||!remote||!peerAddress.equals(getSharedPreferences("watch",0).getString("phone","")))return;
        String id="";String error="";String result="";
        try{JSONObject j=new JSONObject(packet);id=j.optString("id");if(j.optInt("v")!=Wire.VERSION)throw new IllegalArgumentException("Incompatible controller version");
            if(id.isEmpty()||id.length()>100)throw new IllegalArgumentException("Invalid request ID");
            String cached=replies.get(id);if(cached!=null){send(socket,cached);publish();return;}
            String op=j.optString("op");
            if("start".equals(op)){
                if(j.has("capture")&&!capture.equals(j.optString("capture")))error="Recording changed. Check watch status.";
                else{startRecording();if(!busy())error=message;}
            }
            else if("stop".equals(op)){
                if(j.has("capture")&&!capture.equals(j.optString("capture")))error="Recording changed. Check watch status.";
                else{
                    Policy.Result finalState=stopRecording("",false);
                    result=finalState.name();
                    if(!finalState.ok())error=finalState.text;
                }
            }
            else if("settings".equals(op)){if(!j.has("settings"))throw new IllegalArgumentException("Missing settings");error=update(new Settings(j.getJSONObject("settings")),false);}
            else if(!"status".equals(op))error="Unknown command";
        }catch(Exception e){error=e.getMessage()==null?"Invalid command":e.getMessage();}
        JSONObject ack=new JSONObject();try{ack.put("v",Wire.VERSION).put("type","ack").put("id",id).put("ok",error.isEmpty()).put("error",error).put("result",result);}catch(JSONException ignored){}
        String encoded=ack.toString();if(!id.isEmpty()){replies.put(id,encoded);while(replies.size()>64)replies.remove(replies.keySet().iterator().next());}send(socket,encoded);publish();
    }
    // Writes are handed to a bounded single worker: a slow peer must not block camera stop/storage protection.
    private final java.util.concurrent.ThreadPoolExecutor writer=new java.util.concurrent.ThreadPoolExecutor(1,1,30,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<Runnable>(32),new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
    private void send(BluetoothSocket socket,String text){if(!alive)return;try{writer.execute(()->{try{Wire.write(socket.getOutputStream(),text);}catch(Exception e){try{socket.close();}catch(Exception ignored){}}});}catch(Exception ignored){}}
    public void onDestroy(){alive=false;remote=false;listenerGeneration++;closeBluetooth();instance=null;
        work.post(()->{if(busy()||uri!=null)stopRecording("Watch control closed",false);else publish();work.removeCallbacksAndMessages(null);writer.shutdownNow();thread.quitSafely();});
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
