// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;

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
    private Settings settings;private JSONArray cameras;
    private CameraDevice camera;private CameraCaptureSession session;private MediaRecorder recorder;
    private ParcelFileDescriptor file;private Uri uri;private PowerManager.WakeLock wake;
    private volatile BluetoothServerSocket server;private volatile BluetoothSocket peer;
    private volatile boolean alive,remote;private volatile int listenerGeneration=0;
    private volatile String peerAddress="";
    private volatile boolean starting,recording;private volatile long started;private int generation;private volatile String message="Ready",resolution="";
    private int battery=-1;private long free;
    private final LinkedHashMap<String,String> replies=new LinkedHashMap<String,String>();
    public static JSONObject status() { try{return new JSONObject(snapshot);}catch(Exception e){return new JSONObject();} }
    public void onCreate() {
        super.onCreate();instance=this;alive=true;
        thread=new HandlerThread("QVR-watch");thread.start();work=new Handler(thread.getLooper());
        NotificationChannel ch=new NotificationChannel("watch","QVR Watch",NotificationManager.IMPORTANCE_LOW);ch.setSound(null,null);ch.enableVibration(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        settings=Settings.load(this);cameras=Cameras.list(this);
        if(!Cameras.contains(cameras,settings.camera)&&cameras.length()>0){settings.camera=cameras.optJSONObject(0).optString("id");settings.revision++;settings.save(this);}
        work.post(()->{Files.recover(this);publish();work.post(tick);});
    }
    public int onStartCommand(Intent intent,int flags,int id) {
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        String action=intent.getStringExtra("action");if(action==null)action="arm";
        if("shutdown".equals(action)){work.post(()->{remote=false;closeBluetooth();stopRecording("Phone control disabled",false);stopSelf();});return START_NOT_STICKY;}
        try {
            int types=ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)types|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            boolean enable=intent.getBooleanExtra("remote",false)||remote;
            if(enable&&Build.VERSION.SDK_INT>=34)types|=ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE;
            startForeground(1,notification(),types);
        }catch(Exception e){message="Open QVR Watch and approve camera/microphone permissions to enable control";publish();stopSelf();return START_NOT_STICKY;}
        final String command=action;
        final boolean enable=intent.getBooleanExtra("remote",false);
        final String requestedPhone=intent.getStringExtra("phone");
        work.post(()->{
            if(enable){if(requestedPhone!=null&&!requestedPhone.equals(peerAddress)){peerAddress=requestedPhone;listenerGeneration++;closeBluetooth();}
                remote=true;peerAddress=getSharedPreferences("watch",0).getString("phone",peerAddress);startListener();}
            if("start".equals(command))startRecording();else if("stop".equals(command))stopRecording("Saved",false);
            else if("disable_remote".equals(command)){remote=false;listenerGeneration++;closeBluetooth();message="Phone control disabled";}
            publish();
            if(!remote&&!recording&&!starting)stopSelf();
        });
        return START_NOT_STICKY;
    }
    private Notification notification() {
        Intent open=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,WatchService.class).putExtra("action","stop");
        PendingIntent end=PendingIntent.getService(this,2,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent off=new Intent(this,WatchService.class).putExtra("action","shutdown");
        PendingIntent disable=PendingIntent.getService(this,3,off,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,"watch").setSmallIcon(uk.co.qvr.watch.R.drawable.ic_record).setContentTitle("QVR Watch").setContentText(recording?"Recording · "+Policy.elapsed(SystemClock.elapsedRealtime()-started):starting?"Starting recording":"Phone control ready").setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).setDefaults(0).setVisibility(Notification.VISIBILITY_PUBLIC);
        if(recording||starting)b.addAction(new Notification.Action.Builder(null,"Stop",end).build());
        b.addAction(new Notification.Action.Builder(null,"Disable",disable).build());return b.build();
    }
    private void publish() {
        battery=battery();try{free=Files.free();}catch(Exception e){free=0;}
        JSONObject s=new JSONObject();
        try{s.put("v",Wire.VERSION).put("type","status").put("state",recording?"recording":starting?"starting":"idle").put("recording",recording).put("starting",starting).put("armed",remote).put("connected",peer!=null&&peer.isConnected()).put("settings",settings.json()).put("cameras",cameras).put("battery",battery).put("free",free).put("elapsed",recording?SystemClock.elapsedRealtime()-started:0).put("message",message).put("resolution",resolution);}catch(JSONException ignored){}
        snapshot=s.toString();
        if(alive){try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(1,notification());}catch(Exception ignored){} }
        BluetoothSocket p=peer;if(p!=null)send(p,s.toString());
    }
    private int battery() { Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b==null)return -1;int level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,100);return level<0||scale<=0?-1:(int)(100L*level/scale); }
    private final Runnable tick=new Runnable(){public void run(){if(!alive)return;
        if(recording||starting){String blocked=Policy.blockReason(safeFree(),battery());if(!blocked.isEmpty())stopRecording(blocked,false);}
        publish();work.postDelayed(this,2000);
    }};
    private long safeFree(){try{return Files.free();}catch(Exception e){return 0;}}
    private void startRecording() {
        if(recording||starting){publish();return;}
        String reason=Policy.blockReason(safeFree(),battery());if(!reason.isEmpty()){message=reason;publish();return;}
        if(cameras.length()==0){message="No video camera available";publish();return;}
        if(!Cameras.contains(cameras,settings.camera)){message="Selected camera unavailable";publish();return;}
        if(settings.audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){message="Approve microphone permission on the watch, or turn sound off";publish();return;}
        starting=true;message="Starting";final int token=++generation;publish();
        try {
            PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,getPackageName()+":recording");wake.acquire();
            CameraManager manager=(CameraManager)getSystemService(CAMERA_SERVICE);
            CameraCharacteristics ch=manager.getCameraCharacteristics(settings.camera);
            final int[] size=Cameras.size(ch,settings.quality);resolution=size[0]+" × "+size[1];
            final Range<Integer> fps=Cameras.fps(ch);final int rate=fps==null?30:Math.max(1,Math.min(30,fps.getUpper()));
            uri=Files.create(this);file=getContentResolver().openFileDescriptor(uri,"rw");if(file==null)throw new IOException("Cannot open recording file");
            recorder=new MediaRecorder();if(settings.audio)recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setOutputFile(file.getFileDescriptor());recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);recorder.setVideoSize(size[0],size[1]);recorder.setVideoFrameRate(rate);
            recorder.setVideoEncodingBitRate((int)Math.max(500000,Math.min(10000000,(long)size[0]*size[1]*4)));
            if(settings.audio){recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioSamplingRate(44100);recorder.setAudioEncodingBitRate(96000);}
            Integer sensor=ch.get(CameraCharacteristics.SENSOR_ORIENTATION);if(sensor!=null)recorder.setOrientationHint(sensor);
            long fileBudget=Policy.budget(safeFree());if(fileBudget<=0)throw new IOException("Storage filled while starting");recorder.setMaxFileSize(fileBudget);if(settings.minutes>0)recorder.setMaxDuration(settings.minutes*60000);
            recorder.setOnInfoListener((mr,what,extra)->work.post(()->{
                if(token!=generation)return;
                if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)stopRecording("Time limit reached",true);
                else if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED){stopRecording("Storage limit reached",false);}
            }));
            recorder.setOnErrorListener((mr,what,extra)->work.post(()->{if(token==generation)stopRecording("Recorder error "+what,false);}));
            recorder.prepare();
            work.postDelayed(()->{if(token==generation&&starting)stopRecording("Camera took too long to start",false);},15000);
            manager.openCamera(settings.camera,new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice c){if(token!=generation||!alive){c.close();return;}camera=c;
                    try{Surface surface=recorder.getSurface();CaptureRequest.Builder req=c.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);req.addTarget(surface);if(fps!=null)req.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,fps);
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
    private void fail(String prefix,Exception e){stopRecording(prefix+(e!=null&&e.getMessage()!=null?": "+e.getMessage():""),false);}
    private void stopRecording(String reason,boolean timed) {
        boolean had=recording,wasStarting=starting;generation++;starting=false;recording=false;
        boolean valid=false;
        if(session!=null){try{session.stopRepeating();session.abortCaptures();}catch(Exception ignored){}try{session.close();}catch(Exception ignored){}session=null;}
        if(recorder!=null){if(had)try{recorder.stop();valid=true;}catch(Exception ignored){}
            try{recorder.reset();recorder.release();}catch(Exception ignored){}recorder=null;}
        if(camera!=null){try{camera.close();}catch(Exception ignored){}camera=null;}
        if(file!=null){try{file.close();}catch(Exception ignored){}file=null;}
        if(uri!=null){if(had&&!valid)valid=Files.duration(this,uri)>0;try{Files.finish(this,uri,valid);}catch(Exception e){valid=false;reason="Could not publish recording: "+e.getMessage();}uri=null;}
        if(wake!=null){if(wake.isHeld())wake.release();wake=null;}
        if(had&&!valid&&!reason.startsWith("Could not publish"))reason="Recording could not be saved (too short or interrupted)";
        message=reason;publish();
        if(Policy.rotate(timed,settings.segments,Policy.blockReason(safeFree(),battery()))&&valid){final int restartToken=generation;work.postDelayed(()->{if(alive&&generation==restartToken&&!recording&&!starting)startRecording();},400);}
        else if(!remote&&(had||wasStarting))stopSelf();
    }
    public void localSettings(Settings next,java.util.function.Consumer<String> reply){work.post(()->{String error=update(next);publish();new Handler(Looper.getMainLooper()).post(()->reply.accept(error));});}
    private String update(Settings next) {
        if(recording||starting)return "Stop recording before changing settings";
        if(next.revision!=settings.revision)return "Settings changed; reopen Settings and try again";
        String error=next.validate();if(!error.isEmpty())return error;
        if(!Cameras.contains(cameras,next.camera))return "Camera unavailable";
        if(next.audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return "Approve microphone permission on the watch first";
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
                    peer=socket;work.post(()->{message="Phone connected";publish();});
                    try{InputStream in=socket.getInputStream();String line;while(alive&&remote&&(line=Wire.read(in))!=null){final String packet=line;work.post(()->command(socket,packet));}}
                    finally{if(peer==socket)peer=null;try{socket.close();}catch(Exception ignored){}work.post(()->{if(alive){if(!recording&&!starting)message="Phone disconnected · recording controls ready";publish();}});}
                }
            }catch(Exception e){if(alive&&remote){work.post(()->{if(!recording&&!starting)message="Bluetooth: "+e.getMessage();publish();});}}
            finally{try{if(server!=null)server.close();}catch(Exception ignored){}server=null;}
            if(alive&&remote)try{Thread.sleep(3000);}catch(InterruptedException ignored){}
        }
        work.post(()->{listener=null;if(alive&&remote)startListener();});
    },"QVR-Bluetooth-listener");listener.start();}
    private void command(BluetoothSocket socket,String packet) {
        if(socket!=peer||!remote)return;
        String id="";String error="";
        try{JSONObject j=new JSONObject(packet);id=j.optString("id");if(j.optInt("v")!=Wire.VERSION)throw new IllegalArgumentException("Incompatible controller version");
            if(id.isEmpty()||id.length()>100)throw new IllegalArgumentException("Invalid request ID");
            String cached=replies.get(id);if(cached!=null){send(socket,cached);publish();return;}
            String op=j.optString("op");
            if("start".equals(op)){startRecording();if(!starting&&!recording)error=message;}
            else if("stop".equals(op)){stopRecording("Saved from phone",false);}
            else if("settings".equals(op)){if(!j.has("settings"))throw new IllegalArgumentException("Missing settings");error=update(new Settings(j.getJSONObject("settings")));}
            else if(!"status".equals(op))error="Unknown command";
        }catch(Exception e){error=e.getMessage()==null?"Invalid command":e.getMessage();}
        JSONObject ack=new JSONObject();try{ack.put("v",Wire.VERSION).put("type","ack").put("id",id).put("ok",error.isEmpty()).put("error",error);}catch(JSONException ignored){}
        String encoded=ack.toString();if(!id.isEmpty()){replies.put(id,encoded);while(replies.size()>64)replies.remove(replies.keySet().iterator().next());}send(socket,encoded);publish();
    }
    // Writes are handed to a bounded single worker: a slow peer must not block camera stop/storage protection.
    private final java.util.concurrent.ThreadPoolExecutor writer=new java.util.concurrent.ThreadPoolExecutor(1,1,30,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<Runnable>(32),new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
    private void send(BluetoothSocket socket,String text){if(!alive)return;try{writer.execute(()->{try{Wire.write(socket.getOutputStream(),text);}catch(Exception e){try{socket.close();}catch(Exception ignored){}}});}catch(Exception ignored){}}
    public void onDestroy(){alive=false;remote=false;listenerGeneration++;closeBluetooth();instance=null;
        work.post(()->{if(recording||starting||uri!=null)stopRecording("Watch control closed",false);else publish();work.removeCallbacksAndMessages(null);writer.shutdownNow();thread.quitSafely();});
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
