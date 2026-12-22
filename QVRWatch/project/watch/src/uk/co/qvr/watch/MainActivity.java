// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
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
    private TextView status,timer,details;private Button record,settingsButton,remoteButton;private RadioButton c1,c2;
    private Handler handler=new Handler();private boolean refreshing;private JSONArray cameras;private String pending="";private Runnable permissionSave;
    protected void onCreate(Bundle b){super.onCreate(b);render();}
    private void render(){LinearLayout root=Ui.screen(this,"QVR Watch",true);
        cameras=Cameras.list(this);uk.co.qvr.link.Settings s=uk.co.qvr.link.Settings.load(this);
        if(!Cameras.contains(cameras,s.camera)&&cameras.length()>0){s.camera=cameras.optJSONObject(0).optString("id");s.revision++;s.save(this);}
        RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.VERTICAL);c1=new RadioButton(this);c2=new RadioButton(this);c1.setText("Camera 1");c2.setText("Camera 2");c1.setTextColor(Ui.TEXT);c2.setTextColor(Ui.TEXT);c1.setTextSize(12);c2.setTextSize(12);c1.setId(101);c2.setId(102);
        group.addView(c1,new RadioGroup.LayoutParams(-1,-2));group.addView(c2,new RadioGroup.LayoutParams(-1,-2));c1.setMinHeight(Ui.dp(this,48));c2.setMinHeight(Ui.dp(this,48));root.addView(group);
        c1.setOnClickListener(v->select(0));c2.setOnClickListener(v->select(1));
        timer=Ui.text(this,"00:00:00",27);Ui.fitTimer(timer,27);root.addView(timer);
        status=Ui.text(this,"Ready",13);root.addView(status);
        record=Ui.button(this,root,"Record",null);Ui.primary(record,false);
        settingsButton=Ui.button(this,root,"Settings",v->settings());
        Ui.button(this,root,"Recordings",v->startActivity(new Intent(this,GalleryActivity.class)));
        remoteButton=Ui.button(this,root,"Phone control",v->remote());
        details=Ui.text(this,"",11);details.setTextColor(Ui.MUTED);root.addView(details);
        Ui.note(this,root,"1.0.2-beta2 · Android 10+\nBased on QVR Watch by Jonathan Jackson – torusapps.com\nOpen source, GPL-3.0: github.com/CustomGPTer/qvr-watch");refresh();
    }
    private void select(int n){if(refreshing||n>=cameras.length())return;JSONObject live=WatchService.status();if(live.optBoolean("recording")||live.optBoolean("starting"))return;
        uk.co.qvr.link.Settings s=WatchService.instance==null?uk.co.qvr.link.Settings.load(this):new uk.co.qvr.link.Settings(live.optJSONObject("settings")!=null?live.optJSONObject("settings"):new JSONObject());s.camera=cameras.optJSONObject(n).optString("id");
        WatchService service=WatchService.instance;if(service!=null)service.localSettings(s,error->{if(!error.isEmpty())Ui.toast(this,error);refresh();});else{s.revision++;s.save(this);refresh();}}
    private void refresh(){refreshing=true;JSONObject st=WatchService.status();WatchService service=WatchService.instance;
        boolean live=service!=null;boolean busy=live&&(st.optBoolean("recording")||st.optBoolean("starting"));
        uk.co.qvr.link.Settings s=live&&st.optJSONObject("settings")!=null?new uk.co.qvr.link.Settings(st.optJSONObject("settings")):uk.co.qvr.link.Settings.load(this);
        c1.setEnabled(!busy&&cameras.length()>0);c2.setEnabled(!busy&&cameras.length()>1);
        c1.setChecked(cameras.length()>0&&cameras.optJSONObject(0).optString("id").equals(s.camera));c2.setChecked(cameras.length()>1&&cameras.optJSONObject(1).optString("id").equals(s.camera));
        if(!record.isPressed()){
            String capture=st.optString("capture");
            record.setEnabled(busy||cameras.length()>0);
            record.setText(busy?"Stop":"Record");Ui.primary(record,busy);
            record.setOnClickListener(v->{
                if(busy){
                    if(WatchService.instance==service)service("stop",false,null,capture);
                }else request("start");
            });
        }
        settingsButton.setEnabled(!busy);
        timer.setText(Policy.elapsed(Policy.clock(live&&st.optBoolean("recording"),st.optLong("elapsed"),st.optLong("sampled"),SystemClock.elapsedRealtime())));
        status.setText(st.optString("message","Ready")+(busy&&!st.optString("resolution").isEmpty()?"\n"+st.optString("resolution"):""));
        remoteButton.setText(live&&st.optBoolean("armed")?"Phone control: on":"Phone control: off");
        long free=st.optLong("free",-1);details.setText((live&&st.optInt("battery",-1)>=0?st.optInt("battery")+"% battery · ":"")+(free>=0?String.format(Locale.UK,"%.0f MB free",free/1048576.0):"Camera 2 unavailable on single-camera watches"));refreshing=false;
    }
    private final Runnable loop=new Runnable(){public void run(){refresh();handler.postDelayed(this,250);}};
    protected void onResume(){super.onResume();handler.post(loop);}
    protected void onPause(){handler.removeCallbacks(loop);super.onPause();}
    private void request(String action){pending=action;ArrayList<String> needed=new ArrayList<String>();
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.CAMERA);
        if(uk.co.qvr.link.Settings.load(this).audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.RECORD_AUDIO);
        if("remote".equals(action)&&Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.BLUETOOTH_CONNECT);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),41);return;}afterPermissions();}
    public void onRequestPermissionsResult(int code,String[] p,int[] r){super.onRequestPermissionsResult(code,p,r);if(code==41&&!pending.isEmpty())afterPermissions();
        if(code==43){
            Runnable save=permissionSave;permissionSave=null;
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){if(save!=null)save.run();}
            else Ui.toast(this,"Sound requires microphone access. Switch Record sound off to record silently.");
        }
    }
    private void afterPermissions(){if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,"Camera permission is needed. Enable it in Android app settings if previously denied.");return;}
        if(uk.co.qvr.link.Settings.load(this).audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,"Microphone permission needed, or turn sound off in Settings.");return;}
        if("remote".equals(pending))choosePhone();else service(pending,false,null);pending="";}
    private void service(String action,boolean remote,String phone){service(action,remote,phone,null);}
    private void service(String action,boolean remote,String phone,String capture){try{Intent i=new Intent(this,WatchService.class).putExtra("action",action).putExtra("remote",remote);if(phone!=null)i.putExtra("phone",phone);if(capture!=null)i.putExtra("capture",capture);startForegroundService(i);}catch(Exception e){Ui.toast(this,"Cannot enable recording: "+e.getMessage());}}
    private void remote(){if(WatchService.instance!=null&&WatchService.status().optBoolean("armed")){
        new AlertDialog.Builder(this).setTitle("Phone control").setItems(new String[]{"Keep enabled","Disable phone control","Change authorised phone"},(d,n)->{if(n==1)service("disable_remote",false,null);if(n==2)request("remote");}).show();
    }else request("remote");}
    private void choosePhone(){try{
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,"Allow Nearby devices permission to use phone control");return;}
        BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();if(adapter==null){Ui.toast(this,"This device has no Bluetooth adapter");return;}
        if(!adapter.isEnabled()){pending="remote";startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),42);return;}
        ArrayList<BluetoothDevice> devices=new ArrayList<BluetoothDevice>(adapter.getBondedDevices());String[] names=new String[devices.size()+1];for(int i=0;i<devices.size();i++){BluetoothDevice dev=devices.get(i);names[i]=(dev.getName()==null?"Paired device":dev.getName())+"\n"+dev.getAddress();}names[devices.size()]="Pair a phone in Bluetooth settings…";
        new AlertDialog.Builder(this).setTitle("Authorise one paired phone").setItems(names,(d,n)->{if(n==devices.size()){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return;}String address=devices.get(n).getAddress();getSharedPreferences("watch",0).edit().putString("phone",address).commit();service("arm",true,address);Ui.toast(this,"Phone control enabled. Select this watch in QVR Watch Control.");}).setNegativeButton("Cancel",null).show();
    }catch(Exception e){Ui.toast(this,"Bluetooth unavailable: "+e.getMessage());}}
    protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==42&&result==RESULT_OK)choosePhone();}
    private void settings(){JSONObject st=WatchService.status();if(WatchService.instance!=null&&(st.optBoolean("recording")||st.optBoolean("starting"))){Ui.toast(this,"Stop recording before changing settings");return;}
        uk.co.qvr.link.Settings s=WatchService.instance!=null&&st.optJSONObject("settings")!=null?new uk.co.qvr.link.Settings(st.optJSONObject("settings")):uk.co.qvr.link.Settings.load(this);
        SettingsForm form=new SettingsForm(this,s,cameras);ScrollView sc=new ScrollView(this);sc.addView(form.view);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Watch settings").setView(sc).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();dialog.setOnShowListener(x->dialog.getButton(-1).setOnClickListener(v->{uk.co.qvr.link.Settings next=form.value();String error=next.validate();if(!error.isEmpty()){Ui.toast(this,error);return;}
            Runnable save=()->{
                if(!dialog.isShowing()||isFinishing()||isDestroyed())return;
                WatchService service=WatchService.instance;
                if(service!=null)service.localSettings(next,result->{if(result.isEmpty()){dialog.dismiss();refresh();}else Ui.toast(this,result);});
                else{
                    if(next.revision!=uk.co.qvr.link.Settings.load(this).revision){Ui.toast(this,"Reopen Settings to see changes");return;}
                    next.revision++;next.save(this);dialog.dismiss();refresh();
                }
            };
            if(next.audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                permissionSave=save;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},43);
            }else save.run();
        }));dialog.show();}
}
