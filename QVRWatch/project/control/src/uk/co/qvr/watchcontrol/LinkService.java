// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watchcontrol;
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
    private static volatile String watchState="{}";
    public static volatile String message="Not connected",lastResult="";
    public static volatile boolean connected=false;
    public static volatile long lastSeen=0;
    public static volatile String pending="";
    private volatile long pendingSince,connectedAt;private volatile String address="";private volatile boolean alive;
    private volatile BluetoothSocket socket;
    private Handler handler=new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor writer=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(16),new ThreadPoolExecutor.AbortPolicy());
    public static JSONObject state(){try{return new JSONObject(watchState);}catch(Exception e){return new JSONObject();}}
    public static boolean fresh(){return connected&&SystemClock.elapsedRealtime()-lastSeen<8000;}
    public void onCreate(){super.onCreate();instance=this;alive=true;
        NotificationChannel channel=new NotificationChannel("link","Watch connection",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.enableVibration(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
    }
    public int onStartCommand(Intent intent,int flags,int id){if(intent==null){stopSelf();return START_NOT_STICKY;}if(intent.getBooleanExtra("disconnect",false)){stopSelf();return START_NOT_STICKY;}
        try{startForeground(2,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);}catch(Exception e){message="Cannot keep Bluetooth connection: "+e.getMessage();stopSelf();return START_NOT_STICKY;}
        String next=getSharedPreferences("control",0).getString("watch","");if(next.isEmpty()){message="Choose a paired watch";stopSelf();return START_NOT_STICKY;}
        if(!next.equals(address)){address=next;close();}startThread();handler.removeCallbacks(check);handler.post(check);return START_NOT_STICKY;
    }
    private Notification notification(){PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent disconnect=PendingIntent.getService(this,1,new Intent(this,LinkService.class).putExtra("disconnect",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,"link").setSmallIcon(uk.co.qvr.watchcontrol.R.drawable.ic_record).setContentTitle("QVR Watch Control").setContentText(message).setContentIntent(open).setOngoing(true).setDefaults(0).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"Disconnect",disconnect).build()).build();}
    private void updateNotification(){if(alive)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(2,notification());}
    private Thread link;
    private void startThread(){if(link!=null&&link.isAlive())return;link=new Thread(()->{
        while(alive){BluetoothSocket current=null;
            try{BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();if(adapter==null||!adapter.isEnabled())throw new IOException("Enable Bluetooth on the phone");
                BluetoothDevice device=adapter.getRemoteDevice(address);if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Pair this watch in Bluetooth settings first");
                message="Connecting to watch…";handler.post(()->updateNotification());
                current=device.createRfcommSocketToServiceRecord(Wire.SERVICE);socket=current;final BluetoothSocket attempt=current;
                handler.postDelayed(()->{if(alive&&socket==attempt&&!connected)try{attempt.close();}catch(Exception ignored){}},20000);
                current.connect();if(!alive){current.close();break;}connected=true;lastSeen=0;connectedAt=SystemClock.elapsedRealtime();message="Connected · waiting for watch status";
                InputStream in=current.getInputStream();String packet;
                while(alive&&socket==current&&(packet=Wire.read(in))!=null){JSONObject j=new JSONObject(packet);if(j.optInt("v")!=Wire.VERSION)throw new IOException("Incompatible watch app version");
                    if("status".equals(j.optString("type"))){watchState=packet;lastSeen=SystemClock.elapsedRealtime();message="Connected";handler.post(()->updateNotification());}
                    else if("ack".equals(j.optString("type"))&&j.optString("id").equals(pending)){lastResult=j.optBoolean("ok")?"Command accepted":j.optString("error","Command failed");pending="";}
                }
                throw new IOException("Watch disconnected");
            }catch(Exception e){if(alive){message=e.getMessage()==null?"Connection lost":e.getMessage();if(!pending.isEmpty())lastResult="Connection lost. Check watch status after reconnecting.";}}
            finally{connected=false;lastSeen=0;pending="";if(socket==current)socket=null;try{if(current!=null)current.close();}catch(Exception ignored){}handler.post(()->updateNotification());}
            if(alive)try{Thread.sleep(4000);}catch(InterruptedException ignored){}
        }
    },"QVR-phone-link");link.start();}
    private final Runnable check=new Runnable(){public void run(){if(!alive)return;
        if(connected&&SystemClock.elapsedRealtime()-(lastSeen>0?lastSeen:connectedAt)>10000){message="Watch status timed out; reconnecting";close();}
        if(!pending.isEmpty()&&SystemClock.elapsedRealtime()-pendingSince>10000){pending="";lastResult="No acknowledgement. Check current watch status before trying again.";close();}
        handler.postDelayed(this,1000);
    }};
    public synchronized String command(String operation,JSONObject settings){
        if(!fresh()||socket==null)return "Watch is not connected with current status";
        if(!pending.isEmpty())return "Waiting for the previous command";
        final BluetoothSocket current=socket;
        JSONObject packet=new JSONObject();String id=UUID.randomUUID().toString();
        try{packet.put("v",Wire.VERSION).put("id",id).put("op",operation);if(settings!=null)packet.put("settings",settings);}catch(Exception e){return "Invalid settings";}
        pending=id;pendingSince=SystemClock.elapsedRealtime();lastResult="Sending…";
        try{writer.execute(()->{try{if(current!=socket)throw new IOException("Connection changed");Wire.write(current.getOutputStream(),packet.toString());}catch(Exception e){pending="";lastResult="Command was not confirmed; reconnect and check watch status";try{current.close();}catch(Exception ignored){}}});}
        catch(RejectedExecutionException e){pending="";return "Connection busy; try again";}
        return "";
    }
    private synchronized void close(){connected=false;lastSeen=0;try{if(socket!=null)socket.close();}catch(Exception ignored){}socket=null;}
    public void onDestroy(){alive=false;handler.removeCallbacksAndMessages(null);close();if(link!=null)link.interrupt();writer.shutdownNow();instance=null;pending="";message="Disconnected";lastResult="";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
