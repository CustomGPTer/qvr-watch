// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import uk.co.qvr.link.R;
import uk.co.qvr.link.Str;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import uk.co.qvr.link.*;

public final class MainActivity extends Activity {
    private TextView status,timer,details;private Button record,settingsButton,remoteButton;private RadioButton c1,c2;
    private Handler handler=new Handler();private boolean refreshing;private JSONArray cameras;private String pending="",pendingCapture="";
    // Kept when Android rebuilds the screen, so an open question or half-made change is not lost.
    private static final String PROCESS=UUID.randomUUID().toString();
    private AlertDialog settingsDialog,picker;private SettingsForm form;private boolean saveAfterPermission;
    private String arming="";private long armingSince;
    private volatile long idleFree=-1;private final java.util.concurrent.ExecutorService storage=java.util.concurrent.Executors.newSingleThreadExecutor();private int turns;
    @Override protected void attachBaseContext(Context base){super.attachBaseContext(base);Str.init(base,"watch");Str.apply(this);}
    protected void onCreate(Bundle b){super.onCreate(b);render();if(b!=null)restore(b);}
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);
        b.putString("process",PROCESS);b.putString("pending",pending);b.putString("pendingCapture",pendingCapture);
        b.putBoolean("picking",picker!=null&&picker.isShowing());
        if(settingsDialog!=null&&settingsDialog.isShowing()){b.putString("draft",form.value().json().toString());b.putBoolean("saveAfterPermission",saveAfterPermission);}
    }
    private void restore(Bundle b){
        // The app was closed in between, so nothing starts by itself. A draft is only shown again.
        boolean same=PROCESS.equals(b.getString("process"));
        if(same){pending=b.getString("pending","");pendingCapture=b.getString("pendingCapture","");}
        String draft=b.getString("draft");
        if(draft!=null)try{
            JSONObject st=WatchService.status();
            if(WatchService.instance==null||!st.optBoolean("recording")&&!st.optBoolean("starting")){
                showSettings(new uk.co.qvr.link.Settings(new JSONObject(draft)));
                saveAfterPermission=same&&b.getBoolean("saveAfterPermission");
            }
        }catch(JSONException ignored){}
        if(same&&b.getBoolean("picking"))choosePhone();
    }
    protected void onDestroy(){if(settingsDialog!=null)settingsDialog.dismiss();if(picker!=null)picker.dismiss();storage.shutdown();super.onDestroy();}
    private void render(){LinearLayout root=Ui.screen(this,"QVR Watch",true);
        boolean[] whole=new boolean[1];cameras=Cameras.list(this,whole);uk.co.qvr.link.Settings s=uk.co.qvr.link.Settings.load(this);
        if(WatchService.instance==null)Cameras.choose(this,cameras,whole[0],s);
        RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.VERTICAL);c1=new RadioButton(this);c2=new RadioButton(this);c1.setText(Str.t(R.string.camera_1));c2.setText(Str.t(R.string.camera_2));c1.setTextColor(Ui.TEXT);c2.setTextColor(Ui.TEXT);c1.setTextSize(12);c2.setTextSize(12);c1.setId(101);c2.setId(102);
        group.addView(c1,new RadioGroup.LayoutParams(-1,-2));group.addView(c2,new RadioGroup.LayoutParams(-1,-2));c1.setMinHeight(Ui.dp(this,48));c2.setMinHeight(Ui.dp(this,48));root.addView(group);
        c1.setOnClickListener(v->select(0));c2.setOnClickListener(v->select(1));
        timer=Ui.text(this,"00:00:00",27);Ui.fitTimer(timer,27);root.addView(timer);
        status=Ui.text(this,Str.t(R.string.ready),13);root.addView(status);
        record=Ui.button(this,root,Str.t(R.string.record),null);record.setId(R.id.primary_action);Ui.primary(record,false);
        settingsButton=Ui.button(this,root,Str.t(R.string.settings),v->settings());
        Ui.button(this,root,Str.t(R.string.recordings),v->startActivity(new Intent(this,GalleryActivity.class)));
        remoteButton=Ui.button(this,root,Str.t(R.string.phone_control),v->remote());
        Ui.button(this,root,Str.t(R.string.language),v->Str.choose(this));
        details=Ui.text(this,"",11);details.setTextColor(Ui.MUTED);root.addView(details);
        Ui.note(this,root,Str.f(R.string.android_10_based_on_qvr,Str.VERSION));refresh();
    }
    private void select(int n){if(refreshing||n>=cameras.length())return;JSONObject live=WatchService.status();if(live.optBoolean("recording")||live.optBoolean("starting"))return;
        uk.co.qvr.link.Settings s=WatchService.instance==null?uk.co.qvr.link.Settings.load(this):new uk.co.qvr.link.Settings(live.optJSONObject("settings")!=null?live.optJSONObject("settings"):new JSONObject());if(s.damaged){Ui.toast(this,Str.show(uk.co.qvr.link.Settings.DAMAGED));refresh();return;}s.camera=cameras.optJSONObject(n).optString("id");
        WatchService service=WatchService.instance;if(service!=null)service.localSettings(s,error->{if(!error.isEmpty())Ui.toast(this,Str.show(error));refresh();});else{s.revision++;if(!s.save(this))Ui.toast(this,Str.show(uk.co.qvr.link.Settings.NOT_SAVED));refresh();}}
    private void refresh(){refreshing=true;JSONObject st=WatchService.status();WatchService service=WatchService.instance;
        boolean live=service!=null;boolean busy=live&&(st.optBoolean("recording")||st.optBoolean("starting"));
        uk.co.qvr.link.Settings s=live&&st.optJSONObject("settings")!=null?new uk.co.qvr.link.Settings(st.optJSONObject("settings")):uk.co.qvr.link.Settings.load(this);
        c1.setEnabled(!busy&&cameras.length()>0);c2.setEnabled(!busy&&cameras.length()>1);
        c1.setChecked(cameras.length()>0&&cameras.optJSONObject(0).optString("id").equals(s.camera));c2.setChecked(cameras.length()>1&&cameras.optJSONObject(1).optString("id").equals(s.camera));
        if(!record.isPressed()){
            String capture=st.optString("capture");
            record.setEnabled(busy?!st.optBoolean("stopping"):cameras.length()>0);
            record.setText(busy?Str.t(R.string.stop):Str.t(R.string.record));Ui.primary(record,busy);
            record.setOnClickListener(v->{
                if(busy){
                    if(WatchService.instance==service)service("stop",false,null,capture);
                }else if(!capture.equals(WatchService.status().optString("capture"))){
                    // Another recording has run since this button was pressed.
                    Ui.toast(this,Str.show("Recording changed. Check watch status."));refresh();
                }else{pendingCapture=capture;request("start");}
            });
        }
        settingsButton.setEnabled(!busy);
        timer.setText(Policy.elapsed(Policy.clock(live&&st.optBoolean("recording"),st.optLong("elapsed"),st.optLong("sampled"),SystemClock.elapsedRealtime())));
        boolean damaged=s.damaged&&!busy;
        status.setText(Str.show(damaged?uk.co.qvr.link.Settings.DAMAGED:!busy&&cameras.length()==0?"No video camera available":st.optString("message","Ready"))+(busy&&!st.optString("resolution").isEmpty()?"\n"+Str.show(st.optString("resolution")):""));
        remoteButton.setText(!live||!st.optBoolean("armed")?Str.t(R.string.phone_control_off):service.readyFor().isEmpty()?Str.t(R.string.phone_control_not_ready):Str.t(R.string.phone_control_on));
        if(!arming.isEmpty()){
            if(live&&arming.equals(service.readyFor())){arming="";Ui.toast(this,Str.t(R.string.phone_control_enabled_select_this));}
            else if(live&&!service.linkError().isEmpty()){arming="";Ui.toast(this,Str.show(service.linkError()));}
            else if(SystemClock.elapsedRealtime()-armingSince>8000)arming="";
        }
        // With no service running nothing else measures the space, so this screen does it every few seconds.
        if(!live&&turns++%20==0&&!storage.isShutdown())storage.execute(()->{long now;try{now=Files.free();}catch(RuntimeException e){now=-1;}idleFree=now;});
        else if(live)turns=0;
        long free=live?st.optLong("free",-1):idleFree;ArrayList<String> facts=new ArrayList<>();
        if(live&&st.optInt("battery",-1)>=0)facts.add(Str.f(R.string.battery,st.optInt("battery")));
        if(free>=0)facts.add(Str.f(R.string.mb_free,Str.number("%.0f",free/1e6)));
        String text=String.join(" · ",facts);
        if(!live&&cameras.length()==1)text+=(text.isEmpty()?"":"\n")+Str.t(R.string.camera_2_unavailable_on_single);
        details.setText(text);refreshing=false;
    }
    private final Runnable loop=new Runnable(){public void run(){refresh();handler.postDelayed(this,250);}};
    protected void onResume(){super.onResume();turns=0;
        JSONObject st=WatchService.status();WatchService service=WatchService.instance;
        if(service==null||!st.optBoolean("recording")&&!st.optBoolean("starting")){cameras=Cameras.newer(this,cameras);if(service!=null)service.refreshCameras();}
        handler.post(loop);}
    protected void onPause(){handler.removeCallbacks(loop);super.onPause();}
    private void request(String action){
        if("start".equals(action)&&current().damaged){Ui.toast(this,Str.show(uk.co.qvr.link.Settings.DAMAGED));settings();return;}
        pending=action;ArrayList<String> needed=new ArrayList<String>();
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.CAMERA);
        if(uk.co.qvr.link.Settings.load(this).audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.RECORD_AUDIO);
        if("remote".equals(action)&&Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.BLUETOOTH_CONNECT);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),41);return;}afterPermissions();}
    public void onRequestPermissionsResult(int code,String[] p,int[] r){super.onRequestPermissionsResult(code,p,r);if(code==41&&!pending.isEmpty())afterPermissions();
        if(code==43){
            boolean save=saveAfterPermission;saveAfterPermission=false;
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){if(save)saveSettings();}
            else Ui.toast(this,Str.t(R.string.sound_requires_microphone_access_switch));
        }
    }
    private void afterPermissions(){if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,Str.t(R.string.camera_permission_is_needed_enable));return;}
        if(uk.co.qvr.link.Settings.load(this).audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,Str.t(R.string.microphone_permission_needed_or_turn));return;}
        if("remote".equals(pending))choosePhone();
        else if("start".equals(pending)){
            // A service that has only just started has no session yet.
            if(!pendingCapture.equals(WatchService.status().optString("capture")))Ui.toast(this,Str.show("Recording changed. Check watch status."));
            else service("start",false,null,WatchService.instance==null?"":pendingCapture);
        }
        pending="";pendingCapture="";}
    private uk.co.qvr.link.Settings current(){JSONObject st=WatchService.status();
        return WatchService.instance!=null&&st.optJSONObject("settings")!=null?new uk.co.qvr.link.Settings(st.optJSONObject("settings")):uk.co.qvr.link.Settings.load(this);}
    private boolean service(String action,boolean remote,String phone){return service(action,remote,phone,null);}
    private boolean service(String action,boolean remote,String phone,String capture){try{Intent i=new Intent(this,WatchService.class).putExtra("action",action).putExtra("remote",remote);if(phone!=null)i.putExtra("phone",phone);if(capture!=null)i.putExtra("capture",capture);startForegroundService(i);return true;}
        catch(Exception e){Ui.toast(this,remote?Str.t(R.string.phone_control_not_ready)+Str.because(e):Str.show("Cannot start recording"+Str.because(e)));return false;}}
    private void remote(){if(WatchService.instance!=null&&WatchService.status().optBoolean("armed")){
        new AlertDialog.Builder(this).setTitle(Str.t(R.string.phone_control)).setItems(new String[]{Str.t(R.string.keep_enabled),Str.t(R.string.disable_phone_control),Str.t(R.string.change_authorised_phone)},(d,n)->{if(n==1)service("disable_remote",false,null);if(n==2)request("remote");}).show();
    }else request("remote");}
    private void choosePhone(){try{
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,Str.t(R.string.allow_nearby_devices_permission_to));return;}
        BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();if(adapter==null){Ui.toast(this,Str.t(R.string.this_device_has_no_bluetooth));return;}
        if(!adapter.isEnabled()){pending="remote";startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),42);return;}
        ArrayList<BluetoothDevice> devices=new ArrayList<BluetoothDevice>(adapter.getBondedDevices());String[] names=new String[devices.size()+1];for(int i=0;i<devices.size();i++){BluetoothDevice dev=devices.get(i);names[i]=(dev.getName()==null?Str.t(R.string.paired_device):dev.getName())+"\n"+dev.getAddress();}names[devices.size()]=Str.t(R.string.pair_a_phone_in_bluetooth);
        picker=new AlertDialog.Builder(this).setTitle(Str.t(R.string.authorise_one_paired_phone)).setItems(names,(d,n)->{if(n==devices.size())Ui.bluetoothSettings(this);else authorise(devices.get(n).getAddress());}).setNegativeButton(Str.t(R.string.cancel),null).show();
    }catch(Exception e){Ui.toast(this,Str.show("Bluetooth unavailable"+Str.because(e)));}}
    /** The success message waits until the watch is really listening for this phone. See refresh(). */
    private void authorise(String address){
        SharedPreferences prefs=getSharedPreferences("watch",0);String before=prefs.getString("phone","");
        if(!prefs.edit().putString("phone",address).commit()){prefs.edit().putString("phone",before).commit();Ui.toast(this,Str.show(uk.co.qvr.link.Settings.NOT_SAVED));return;}
        WatchService running=WatchService.instance;if(running!=null)running.clearLinkError();
        if(service("arm",true,address)){arming=address;armingSince=SystemClock.elapsedRealtime();}
        else if(running!=null)running.disarm();
    }
    protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==42&&result==RESULT_OK)choosePhone();}
    private void settings(){JSONObject st=WatchService.status();if(WatchService.instance!=null&&(st.optBoolean("recording")||st.optBoolean("starting"))){Ui.toast(this,Str.t(R.string.stop_recording_before_changing_settings));return;}
        showSettings(current());}
    private void showSettings(uk.co.qvr.link.Settings s){saveAfterPermission=false;
        form=new SettingsForm(this,s,cameras);ScrollView sc=new ScrollView(this);sc.addView(form.view);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(Str.t(R.string.watch_settings)).setView(sc).setNegativeButton(Str.t(R.string.cancel_short),null).setPositiveButton(Str.t(R.string.save),null).create();settingsDialog=dialog;
        dialog.setOnShowListener(x->dialog.getButton(-1).setOnClickListener(v->{
            uk.co.qvr.link.Settings next=form.value();String error=next.validate();if(!error.isEmpty()){Ui.toast(this,Str.show(error));return;}
            if(next.audio&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                saveAfterPermission=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},43);
            }else saveSettings();
        }));dialog.show();}
    private void saveSettings(){
        AlertDialog dialog=settingsDialog;
        if(dialog==null||!dialog.isShowing()||isFinishing()||isDestroyed())return;
        uk.co.qvr.link.Settings next=form.value();WatchService service=WatchService.instance;
        if(service!=null)service.localSettings(next,result->{if(result.isEmpty()){dialog.dismiss();refresh();}else Ui.toast(this,Str.show(result));});
        else{
            if(next.revision!=uk.co.qvr.link.Settings.load(this).revision){Ui.toast(this,Str.t(R.string.reopen_settings_to_see_changes));return;}
            next.revision++;
            if(!next.save(this)){Ui.toast(this,Str.show(uk.co.qvr.link.Settings.NOT_SAVED));return;}
            dialog.dismiss();refresh();
        }
    }
}
