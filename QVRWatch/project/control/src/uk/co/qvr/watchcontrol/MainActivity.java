// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watchcontrol;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import org.json.*;
import java.util.*;
import uk.co.qvr.link.*;
public final class MainActivity extends Activity {
    private TextView connection,timer,detail,result;private Button record,settings,connect;private Handler handler=new Handler();private boolean chooseAfterPermission;
    protected void onCreate(Bundle b){super.onCreate(b);LinearLayout root=Ui.screen(this,"QVR Watch Control",false);
        Ui.note(this,root,"Bluetooth control · one watch");connection=Ui.text(this,"Not connected",17);root.addView(connection);timer=Ui.text(this,"00:00:00",42);Ui.fitTimer(timer,42);root.addView(timer);
        result=Ui.text(this,"",16);root.addView(result);
        record=Ui.button(this,root,"Start recording",null);Ui.primary(record,false);
        settings=Ui.button(this,root,"Watch settings",null);
        detail=Ui.text(this,"",14);root.addView(detail);
        connect=Ui.button(this,root,"Connect",v->{if(LinkService.instance!=null)stopService(new Intent(this,LinkService.class));else permissions(false);});
        Ui.button(this,root,"Choose / change watch",v->permissions(true));
        Ui.button(this,root,"Setup help",v->new AlertDialog.Builder(this).setTitle("Connect your watch").setMessage("1. Install QVR Watch on the watch and this controller on your phone.\n\n2. Pair them in Android Bluetooth settings.\n\n3. Open QVR Watch, approve camera access and, if recording sound, microphone access, then tap Phone control. Authorise this phone.\n\n4. Here, choose the paired watch and connect.\n\nRecording continues if the phone disconnects. Reconnect to see the actual recording state. If the watch restarts or its control service is stopped, enable Phone control on the watch again.\n\nVideos stay in Movies/QVR Watch on the watch. Use an existing watch file-transfer tool to copy them. The controller has no video-transfer or playback feature.").setPositiveButton("OK",null).show());
        Ui.button(this,root,"About and open source",v->new AlertDialog.Builder(this).setTitle("QVR Watch Control").setMessage("Version 1.0.2-beta2\n© 2026 Jonathan Jackson\n\nBased on QVR Watch by Jonathan Jackson – torusapps.com. Free software under GPL-3.0: you can read the code, check what it does and build it yourself.").setPositiveButton("View source and licence",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/CustomGPTer/qvr-watch")));}catch(Exception e){Ui.toast(this,"github.com/CustomGPTer/qvr-watch");}}).setNegativeButton("Close",null).show());
        Ui.note(this,root,"1.0.2-beta2 · Android 10+");refresh();}
    protected void onResume(){super.onResume();handler.post(loop);}
    protected void onPause(){handler.removeCallbacks(loop);super.onPause();}
    private final Runnable loop=new Runnable(){public void run(){refresh();handler.postDelayed(this,250);}};
    private void refresh(){
        LinkService.ViewState view=LinkService.view();JSONObject s=view.state;
        boolean fresh=view.fresh,busy=s.optBoolean("recording")||s.optBoolean("starting");
        connection.setText(view.connection);
        timer.setText(fresh?Policy.elapsed(Policy.clock(s.optBoolean("recording"),s.optLong("elapsed"),view.lastSeen,SystemClock.elapsedRealtime())):"--:--:--");
        if(!record.isPressed()){
            record.setText(fresh?(busy?"Stop recording":"Start recording"):"Watch not connected");
            Ui.primary(record,fresh&&busy);
            record.setEnabled(fresh&&!view.waiting);
            record.setOnClickListener(v->send(busy?"stop":"start",null,view));
        }
        if(!settings.isPressed()){
            settings.setEnabled(fresh&&!busy&&!view.waiting);
            settings.setOnClickListener(v->settings(view));
        }
        connect.setText(LinkService.instance!=null?"Disconnect":"Connect");
        JSONObject prefs=s.optJSONObject("settings");String selected="";JSONArray cams=s.optJSONArray("cameras");if(prefs!=null&&cams!=null)for(int i=0;i<cams.length();i++){JSONObject c=cams.optJSONObject(i);if(c.optString("id").equals(prefs.optString("camera")))selected=c.optString("label");}
        detail.setText(fresh?selected+"\n"+(s.optInt("battery",-1)>=0?s.optInt("battery")+"% battery · ":"")+String.format(Locale.UK,"%.0f MB free",s.optLong("free")/1048576.0)+(busy?"\n"+s.optString("resolution"):""):"Enable Phone control on the watch, then connect here.");
        String watch=s.optString("message");
        String response=view.result;
        if(response.isEmpty()||watch.startsWith(response))result.setText(watch);
        else result.setText(response+(watch.isEmpty()||view.waiting?"":"\n"+watch));
    }
    private void send(String operation,JSONObject value,LinkService.ViewState view){LinkService link=LinkService.instance;if(link==null){Ui.toast(this,"Connect to the watch first");return;}String error=link.command(operation,value,view);if(!error.isEmpty())Ui.toast(this,error);refresh();}
    private void permissions(boolean choose){chooseAfterPermission=choose;ArrayList<String> needed=new ArrayList<String>();
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.BLUETOOTH_CONNECT);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),71);return;}ready();}
    public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==71)ready();}
    private void ready(){try{
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,"Allow Nearby devices permission to connect");return;}
        BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();if(adapter==null){Ui.toast(this,"No Bluetooth adapter available");return;}
        if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),72);return;}
        if(chooseAfterPermission||getSharedPreferences("control",0).getString("watch","").isEmpty())choose(adapter);else start();
    }catch(Exception e){Ui.toast(this,"Bluetooth error: "+e.getMessage());}}
    protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==72&&result==RESULT_OK)ready();}
    private void choose(BluetoothAdapter adapter){ArrayList<BluetoothDevice> devices=new ArrayList<BluetoothDevice>(adapter.getBondedDevices());String[] names=new String[devices.size()+1];for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);names[i]=(d.getName()==null?"Paired device":d.getName())+"\n"+d.getAddress();}names[devices.size()]="Pair a watch in Bluetooth settings…";
        new AlertDialog.Builder(this).setTitle("Choose one paired watch").setItems(names,(dialog,n)->{if(n==devices.size()){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}LinkService.select(this,devices.get(n).getAddress());refresh();start();}).setNegativeButton("Cancel",null).show();}
    private void start(){try{startForegroundService(new Intent(this,LinkService.class));}catch(Exception e){Ui.toast(this,"Cannot connect: "+e.getMessage());}}
    private void settings(LinkService.ViewState view){if(!view.fresh){Ui.toast(this,"Connect to the watch first");return;}JSONObject state=view.state;JSONObject values=state.optJSONObject("settings");JSONArray cameras=state.optJSONArray("cameras");if(values==null||cameras==null)return;
        SettingsForm form=new SettingsForm(this,new uk.co.qvr.link.Settings(values),cameras);ScrollView sc=new ScrollView(this);sc.addView(form.view);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Watch settings").setView(sc).setNegativeButton("Cancel",null).setPositiveButton("Save to watch",null).create();
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{if(!LinkService.view().fresh||LinkService.instance==null){Ui.toast(this,"Watch disconnected; settings were not sent");return;}
            String error=LinkService.instance.command("settings",form.value().json(),view);if(error.isEmpty())dialog.dismiss();else Ui.toast(this,error);}));dialog.show();}
}
