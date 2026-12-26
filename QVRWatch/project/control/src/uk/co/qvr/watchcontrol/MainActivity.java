// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watchcontrol;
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
    private TextView connection,timer,detail,result;private Button record,settings,connect;private Handler handler=new Handler();private boolean chooseAfterPermission;
    // Kept when Android rebuilds the screen, so choosing a watch or a half-made change is not lost.
    private AlertDialog settingsDialog,picker;private SettingsForm form;private LinkService.ViewState formView;
    @Override protected void attachBaseContext(Context base){super.attachBaseContext(base);Str.init(base,"control");Str.apply(this);}
    protected void onCreate(Bundle b){super.onCreate(b);LinearLayout root=Ui.screen(this,"QVR Watch Control",false);
        Ui.note(this,root,Str.t(R.string.bluetooth_control_one_watch));connection=Ui.text(this,Str.t(R.string.not_connected),17);root.addView(connection);timer=Ui.text(this,"00:00:00",42);Ui.fitTimer(timer,42);root.addView(timer);
        result=Ui.text(this,"",16);root.addView(result);
        record=Ui.button(this,root,Str.t(R.string.start_recording),null);record.setId(R.id.primary_action);Ui.primary(record,false);
        settings=Ui.button(this,root,Str.t(R.string.watch_settings),null);
        detail=Ui.text(this,"",14);root.addView(detail);
        connect=Ui.button(this,root,Str.t(R.string.connect),v->{if(LinkService.instance!=null)stopService(new Intent(this,LinkService.class));else permissions(false);});
        Ui.button(this,root,Str.t(R.string.choose_change_watch),v->permissions(true));
        Ui.button(this,root,Str.t(R.string.language),v->Str.choose(this));
        Ui.button(this,root,Str.t(R.string.setup_help),v->new AlertDialog.Builder(this).setTitle(Str.t(R.string.connect_your_watch)).setMessage(Str.t(R.string.t_1_install_qvr_watch_on)).setPositiveButton(android.R.string.ok,null).show());
        Ui.button(this,root,Str.t(R.string.about_and_open_source),v->new AlertDialog.Builder(this).setTitle("QVR Watch Control").setMessage(Str.f(R.string.version_2026_jonathan_jackson_based,Str.VERSION)).setPositiveButton(Str.t(R.string.view_source_and_licence),(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/CustomGPTer/qvr-watch")));}catch(Exception e){Ui.toast(this,"github.com/CustomGPTer/qvr-watch");}}).setNegativeButton(Str.t(R.string.close),null).show());
        Ui.note(this,root,Str.f(R.string.android_10,Str.VERSION));refresh();if(b!=null)restore(b);}
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);
        b.putBoolean("choose",chooseAfterPermission);b.putBoolean("picking",picker!=null&&picker.isShowing());
        if(settingsDialog!=null&&settingsDialog.isShowing()){b.putString("draft",form.value().json().toString());b.putString("identity",formView.identity);}
    }
    private void restore(Bundle b){
        chooseAfterPermission=b.getBoolean("choose");
        String draft=b.getString("draft");
        if(draft!=null){
            // A draft belongs to one connection. It is never offered to a different one.
            LinkService.ViewState view=LinkService.view();
            if(!view.fresh||!view.identity.equals(b.getString("identity")))Ui.toast(this,Str.t(R.string.watch_disconnected_settings_were_not));
            else try{showSettings(view,new uk.co.qvr.link.Settings(new JSONObject(draft)));}catch(JSONException ignored){}
        }
        if(b.getBoolean("picking")){chooseAfterPermission=true;ready();}
    }
    protected void onDestroy(){if(settingsDialog!=null)settingsDialog.dismiss();if(picker!=null)picker.dismiss();super.onDestroy();}
    protected void onResume(){super.onResume();handler.post(loop);}
    protected void onPause(){handler.removeCallbacks(loop);super.onPause();}
    private final Runnable loop=new Runnable(){public void run(){refresh();handler.postDelayed(this,250);}};
    private void refresh(){
        LinkService.ViewState view=LinkService.view();JSONObject s=view.state;
        boolean fresh=view.fresh,busy=s.optBoolean("recording")||s.optBoolean("starting");
        connection.setText(view.line());
        timer.setText(fresh?Policy.elapsed(Policy.clock(s.optBoolean("recording"),s.optLong("elapsed"),view.lastSeen,SystemClock.elapsedRealtime())):"--:--:--");
        if(!record.isPressed()){
            record.setText(fresh?(busy?Str.t(R.string.stop_recording):Str.t(R.string.start_recording)):Str.t(R.string.watch_not_connected));
            Ui.primary(record,fresh&&busy);
            record.setEnabled(fresh&&!view.waiting&&!s.optBoolean("stopping"));
            record.setOnClickListener(v->send(busy?"stop":"start",null,view));
        }
        if(!settings.isPressed()){
            settings.setEnabled(fresh&&!busy&&!view.waiting);
            settings.setOnClickListener(v->settings(view));
        }
        connect.setText(LinkService.instance!=null?Str.t(R.string.disconnect):Str.t(R.string.connect));
        JSONObject prefs=s.optJSONObject("settings");String selected="";JSONArray cams=s.optJSONArray("cameras");if(prefs!=null&&cams!=null)for(int i=0;i<cams.length();i++){JSONObject c=cams.optJSONObject(i);if(c!=null&&c.optString("id").equals(prefs.optString("camera")))selected=c.optString("label");}
        detail.setText(fresh?Str.show(selected)+"\n"+(s.optInt("battery",-1)>=0?Str.f(R.string.battery,s.optInt("battery"))+" · ":"")+Str.f(R.string.mb_free,Str.number("%.0f",s.optLong("free")/1e6))+(busy?"\n"+Str.show(s.optString("resolution")):""):Str.t(R.string.enable_phone_control_on_the));
        String watch=s.optString("message");
        String response=view.result;
        if(response.isEmpty()||watch.startsWith(response))result.setText(Str.show(watch));
        else result.setText(Str.show(response)+(watch.isEmpty()||view.waiting?"":"\n"+Str.show(watch)));
    }
    private void send(String operation,JSONObject value,LinkService.ViewState view){LinkService link=LinkService.instance;if(link==null){Ui.toast(this,Str.t(R.string.connect_to_the_watch_first));return;}String error=link.command(operation,value,view);if(!error.isEmpty())Ui.toast(this,Str.show(error));refresh();}
    private void permissions(boolean choose){chooseAfterPermission=choose;ArrayList<String> needed=new ArrayList<String>();
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.BLUETOOTH_CONNECT);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),71);return;}ready();}
    public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==71)ready();}
    private void ready(){try{
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){Ui.toast(this,Str.t(R.string.allow_nearby_devices_permission_to_2));return;}
        BluetoothAdapter adapter=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();if(adapter==null){Ui.toast(this,Str.t(R.string.no_bluetooth_adapter_available));return;}
        if(!adapter.isEnabled()){startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),72);return;}
        if(chooseAfterPermission||getSharedPreferences("control",0).getString("watch","").isEmpty())choose(adapter);else start();
    }catch(Exception e){Ui.toast(this,Str.show("Bluetooth error"+Str.because(e)));}}
    protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==72&&result==RESULT_OK)ready();}
    private void choose(BluetoothAdapter adapter){ArrayList<BluetoothDevice> devices=new ArrayList<BluetoothDevice>(adapter.getBondedDevices());String[] names=new String[devices.size()+1];for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);names[i]=(d.getName()==null?Str.t(R.string.paired_device):d.getName())+"\n"+d.getAddress();}names[devices.size()]=Str.t(R.string.pair_a_watch_in_bluetooth);
        picker=new AlertDialog.Builder(this).setTitle(Str.t(R.string.choose_one_paired_watch)).setItems(names,(dialog,n)->{if(n==devices.size()){Ui.bluetoothSettings(this);return;}LinkService.select(this,devices.get(n).getAddress());refresh();start();}).setNegativeButton(Str.t(R.string.cancel),null).show();}
    private void start(){try{startForegroundService(new Intent(this,LinkService.class));}catch(Exception e){Ui.toast(this,Str.show("Cannot connect"+Str.because(e)));}}
    private void settings(LinkService.ViewState view){if(!view.fresh){Ui.toast(this,Str.t(R.string.connect_to_the_watch_first));return;}JSONObject state=view.state;JSONObject values=state.optJSONObject("settings");JSONArray cameras=state.optJSONArray("cameras");if(values==null||cameras==null){Ui.toast(this,Str.show("Check watch status"));return;}
        showSettings(view,new uk.co.qvr.link.Settings(values));}
    private void showSettings(LinkService.ViewState view,uk.co.qvr.link.Settings values){JSONArray cameras=view.state.optJSONArray("cameras");
        formView=view;form=new SettingsForm(this,values,cameras==null?new JSONArray():cameras);ScrollView sc=new ScrollView(this);sc.addView(form.view);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(Str.t(R.string.watch_settings)).setView(sc).setNegativeButton(Str.t(R.string.cancel),null).setPositiveButton(Str.t(R.string.save_to_watch),null).create();settingsDialog=dialog;
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{if(!LinkService.view().fresh||LinkService.instance==null){Ui.toast(this,Str.t(R.string.watch_disconnected_settings_were_not));return;}
            String error=LinkService.instance.command("settings",form.value().json(),view);if(error.isEmpty())dialog.dismiss();else Ui.toast(this,Str.show(error));}));dialog.show();}
}
