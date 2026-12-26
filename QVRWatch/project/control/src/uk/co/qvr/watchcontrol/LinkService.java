// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watchcontrol;
import uk.co.qvr.link.Str;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import uk.co.qvr.link.*;

public final class LinkService extends Service {
    public static volatile LinkService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor writer=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,
        new ArrayBlockingQueue<Runnable>(16),new ThreadPoolExecutor.AbortPolicy());
    private volatile String message="Not connected";
    // Every connection, including a reconnect to the same address, has its own identity.
    private boolean alive,connected;
    private long generation,pendingSince,connectedAt,lastSeen;
    private String address="",identity="",pending="",operation="",lastResult="",confirmed="",finalResult="";
    private JSONObject status=new JSONObject();
    private BluetoothSocket socket;
    private Thread link;

    public static final class ViewState {
        public String connection="Disconnected",result="",identity="",device="";
        public boolean waiting,fresh,unavailable;
        public long lastSeen;
        public JSONObject state=new JSONObject();
        /** The connection in words. The watch's own name and address are never translated or cut. */
        public String line(){
            String words=Str.show(connection);
            if(!device.isEmpty())words="Connected".equals(connection)?words+" · "+device:device+" · "+words;
            return unavailable?words+" · "+Str.show("status unavailable"):words;
        }
    }
    public static ViewState view(){
        LinkService service=instance;
        return service==null?new ViewState():service.snapshot();
    }
    private synchronized ViewState snapshot(){
        ViewState v=new ViewState();
        v.fresh=fresh();
        v.connection=message;v.device=confirmed;v.unavailable=connected&&!v.fresh;
        v.result=lastResult;v.waiting=!pending.isEmpty();
        if(v.fresh){v.identity=identity;v.lastSeen=lastSeen;v.state=status;}
        return v;
    }
    private String selected(){return getSharedPreferences("control",0).getString("watch","");}
    public static void select(Context c,String next){
        LinkService service=instance;
        if(service!=null)service.invalidate();
        c.getSharedPreferences("control",0).edit().putString("watch",next).apply();
    }
    private synchronized boolean matches(long token,String target){
        return alive&&instance==this&&Policy.current(token,generation,target,selected(),address);
    }
    private boolean active(long token,String target,BluetoothSocket attempt){
        return attempt!=null&&attempt==socket&&matches(token,target)
            &&target.equals(attempt.getRemoteDevice().getAddress());
    }
    private boolean fresh(){
        return connected&&lastSeen>0&&SystemClock.elapsedRealtime()-lastSeen<8000
            &&active(generation,address,socket);
    }
    public void onCreate(){
        super.onCreate();Str.init(this,"control");alive=true;instance=this;
        NotificationChannel channel=new NotificationChannel("link",Str.show("Watch connection"),NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
    }
    public synchronized int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||intent.getBooleanExtra("disconnect",false)){invalidate();stopSelf(id);return START_NOT_STICKY;}
        try{startForeground(2,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);}
        catch(Exception e){message="Cannot keep Bluetooth connection"+Str.because(e);stopSelf(id);return START_NOT_STICKY;}
        String next=selected();
        if(next.isEmpty()){message="Choose a paired watch";stopSelf(id);return START_NOT_STICKY;}
        if(!next.equals(address)||link==null||!link.isAlive()){
            invalidate();address=next;
            long token=generation;
            link=new Thread(()->connect(token,next),"QVR-phone-link");link.start();
        }
        handler.removeCallbacks(check);handler.post(check);return START_NOT_STICKY;
    }
    private Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent disconnect=PendingIntent.getService(this,1,new Intent(this,LinkService.class).putExtra("disconnect",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,"link").setSmallIcon(uk.co.qvr.watchcontrol.R.drawable.ic_record)
            .setContentTitle("QVR Watch Control").setContentText(snapshot().line()).setContentIntent(open)
            .setOngoing(true).setDefaults(0).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,Str.show("Disconnect"),disconnect).build()).build();
    }
    private void updateNotification(){
        handler.post(()->{if(alive&&instance==this)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(2,notification());});
    }
    private void connect(long token,String target){
        while(matches(token,target)){
            BluetoothSocket attempt=null;
            try{
                BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();
                if(adapter==null||!adapter.isEnabled())throw new IOException("Enable Bluetooth on the phone");
                BluetoothDevice device=adapter.getRemoteDevice(target);
                if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Pair this watch in Bluetooth settings first");
                synchronized(this){
                    if(!matches(token,target))return;
                    message="Connecting to watch…";updateNotification();
                }
                attempt=device.createRfcommSocketToServiceRecord(Wire.SERVICE);
                final BluetoothSocket current=attempt;
                synchronized(this){
                    if(!matches(token,target)||!target.equals(current.getRemoteDevice().getAddress()))return;
                    socket=current;
                    handler.postDelayed(()->{
                        synchronized(LinkService.this){if(active(token,target,current)&&!connected)close(current);}
                    },20000);
                }
                current.connect();
                synchronized(this){
                    if(!active(token,target,current))return;
                    String name=current.getRemoteDevice().getName();
                    confirmed=(name==null?"Watch":name)+" · "+target;
                    identity=UUID.randomUUID().toString();
                    connected=true;connectedAt=SystemClock.elapsedRealtime();
                    message="waiting for status";updateNotification();
                }
                InputStream in=current.getInputStream();String packet;
                while((packet=Wire.read(in))!=null){
                    JSONObject j;
                    try{j=new JSONObject(packet);}catch(JSONException e){throw new IOException("Incompatible watch app version");}
                    synchronized(this){
                        if(!active(token,target,current))break;
                        if(j.optInt("v")!=Wire.VERSION)throw new IOException("Incompatible watch app version");
                        if("status".equals(j.optString("type"))){
                            // Nothing is shown as live, and no button works, until the whole status makes sense.
                            if(!Status.valid(j))throw new IOException("Incompatible watch app version");
                            // The watch's word replaces an old reply: a new session, a clip since recovered, or a first status after a lost link.
                            if(pending.isEmpty()&&(lastSeen==0||!j.optString("capture").equals(status.optString("capture"))
                                    ||!finalResult.isEmpty()&&!finalResult.equals(j.optString("result")))){lastResult="";finalResult="";}
                            status=j;lastSeen=SystemClock.elapsedRealtime();
                            message="Connected";updateNotification();
                        }else if("ack".equals(j.optString("type"))&&!pending.isEmpty()&&pending.equals(j.optString("id"))){
                            if(!j.optString("result").isEmpty()){
                                try{lastResult=Policy.Result.valueOf(j.optString("result")).text;finalResult="IDLE".equals(j.optString("result"))?"":j.optString("result");}
                                catch(IllegalArgumentException e){lastResult="Check watch status";}
                            }else if(!j.optBoolean("ok"))lastResult=j.optString("error","Command failed");
                            else if("settings".equals(operation))lastResult="Settings saved";
                            else if("stop".equals(operation))lastResult="Check final result on watch";
                            else lastResult="";
                            pending="";
                        }
                    }
                }
                throw new IOException("Watch disconnected");
            }catch(Exception e){
                synchronized(this){
                    // A link that lost() has already closed has its own message.
                    if(matches(token,target)&&socket==attempt){
                        message=Str.tidy(e.getMessage());if(message.isEmpty())message="Connection lost";
                        if(!pending.isEmpty())lastResult="Connection lost. Check watch status after reconnecting.";
                    }
                }
            }finally{
                synchronized(this){
                    if(matches(token,target)&&socket==attempt){resetConnection();updateNotification();}
                }
                close(attempt);
            }
            if(matches(token,target))try{Thread.sleep(4000);}catch(InterruptedException e){return;}
        }
    }
    private final Runnable check=new Runnable(){public void run(){
        synchronized(LinkService.this){
            if(!alive)return;
            long now=SystemClock.elapsedRealtime();
            if(connected&&now-(lastSeen>0?lastSeen:connectedAt)>10000){
                lost("Watch status timed out. Reconnecting","No acknowledgement. Check watch status before trying again.");
            }else if(!pending.isEmpty()&&now-pendingSince>10000){
                lost("Connection lost","No acknowledgement. Check watch status before trying again.");
            }
            handler.postDelayed(this,1000);
        }
    }};
    public synchronized String command(String op,JSONObject settings,ViewState rendered){
        if(!fresh()||!identity.equals(rendered.identity))return "Watch changed. Check the current connection.";
        if(!pending.isEmpty())return "Waiting for the previous command";
        String capture=rendered.state.optString("capture");
        if(!capture.equals(status.optString("capture")))return "Recording changed. Check watch status.";
        final BluetoothSocket current=socket;
        final String target=address;
        final long token=generation;
        JSONObject packet=new JSONObject();String id=UUID.randomUUID().toString();
        try{
            packet.put("v",Wire.VERSION).put("id",id).put("op",op);
            if(rendered.state.has("capture"))packet.put("capture",capture);
            if(settings!=null)packet.put("settings",settings);
        }catch(Exception e){return "Invalid settings";}
        pending=id;operation=op;pendingSince=SystemClock.elapsedRealtime();lastResult="Sending…";finalResult="";
        try{
            writer.execute(()->{
                try{
                    OutputStream out=current.getOutputStream();
                    synchronized(this){
                        if(!active(token,target,current)||!pending.equals(id))return;
                        if(!fresh()||!capture.equals(status.optString("capture")))throw new IOException("Watch state changed");
                    }
                    Wire.write(out,packet.toString());
                }catch(Exception e){
                    synchronized(this){
                        if(active(token,target,current)&&id.equals(pending))
                            lost("Connection lost","Command was not confirmed. Reconnect and check watch status.");
                    }
                }
            });
        }catch(RejectedExecutionException e){pending="";lastResult="";return "Connection busy. Try again.";}
        return "";
    }
    private static void close(BluetoothSocket s){try{if(s!=null)s.close();}catch(Exception ignored){}}
    /** Every way of losing the link ends here, so the label, the last reply and the notification always agree. */
    private void lost(String label,String unanswered){
        if(!pending.isEmpty())lastResult=unanswered;
        message=label;close(socket);resetConnection();updateNotification();
    }
    private void resetConnection(){
        connected=false;lastSeen=0;socket=null;identity="";pending="";confirmed="";status=new JSONObject();
    }
    private synchronized void invalidate(){
        generation++;address="";message="Not connected";lastResult="";finalResult="";
        if(link!=null)link.interrupt();link=null;
        close(socket);resetConnection();
    }
    public synchronized void onDestroy(){
        alive=false;invalidate();handler.removeCallbacksAndMessages(null);writer.shutdownNow();
        if(instance==this)instance=null;
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
    public IBinder onBind(Intent i){return null;}
}
