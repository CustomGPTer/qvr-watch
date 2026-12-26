// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;
import android.content.Context;
import android.view.*;
import android.widget.*;
import org.json.*;
public final class SettingsForm {
    private final Settings base;
    private final Spinner camera,quality,duration;
    private final Switch audio,segments;
    private final JSONArray cameras;
    public final LinearLayout view;
    public SettingsForm(Context c,Settings s,JSONArray cams) {
        base=s;cameras=cams;view=new LinearLayout(c);view.setOrientation(1);view.setPadding(Ui.dp(c,12),0,Ui.dp(c,12),Ui.dp(c,12));
        String[] names=new String[Math.max(1,cams.length())];int index=0;
        for(int i=0;i<cams.length();i++){JSONObject j=cams.optJSONObject(i);names[i]=Str.show(j==null?"Camera "+(i+1):j.optString("label","Camera "+(i+1)));if(j!=null&&j.optString("id").equals(s.camera))index=i;}
        if(cams.length()==0)names[0]=Str.t(R.string.no_camera_available);
        camera=spinner(c,Str.t(R.string.camera),names,index);camera.setEnabled(cams.length()>1);
        quality=spinner(c,Str.t(R.string.video_quality),new String[]{Str.t(R.string.quality_low),Str.t(R.string.quality_medium),Str.t(R.string.quality_high)},s.quality);
        int d=0;for(int i=0;i<Policy.MINUTES.length;i++)if(Policy.MINUTES[i]==s.minutes)d=i;
        duration=spinner(c,Str.t(R.string.duration_per_file),new String[]{Str.t(R.string.unlimited),Str.q(R.plurals.minutes,1,1),Str.q(R.plurals.minutes,5,5),Str.q(R.plurals.minutes,15,15),Str.q(R.plurals.minutes,30,30),Str.q(R.plurals.minutes,60,60)},d);
        audio=new Switch(c);audio.setText(Str.t(R.string.record_sound));audio.setTextColor(Ui.TEXT);audio.setChecked(s.audio);audio.setMinHeight(Ui.dp(c,48));view.addView(audio);
        segments=new Switch(c);segments.setText(Str.t(R.string.start_next_file_at_time));segments.setTextColor(Ui.TEXT);segments.setChecked(s.segments);segments.setMinHeight(Ui.dp(c,48));view.addView(segments);
        Ui.note(c,view,Str.t(R.string.quality_uses_a_supported_camera));
    }
    private Spinner spinner(Context c,String title,String[] items,int selected) {
        TextView label=Ui.text(c,title,14);Spinner sp=new Spinner(c);sp.setId(View.generateViewId());label.setLabelFor(sp.getId());view.addView(label);ArrayAdapter<String> ad=new ArrayAdapter<String>(c,android.R.layout.simple_spinner_item,items);ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setAdapter(ad);sp.setSelection(Math.max(0,Math.min(items.length-1,selected)));sp.setMinimumHeight(Ui.dp(c,48));view.addView(sp,new LinearLayout.LayoutParams(-1,-2));return sp;
    }
    public Settings value() {
        Settings s=new Settings(base.json());JSONObject cam=cameras.optJSONObject(camera.getSelectedItemPosition());if(cam!=null)s.camera=cam.optString("id");s.quality=quality.getSelectedItemPosition();s.minutes=Policy.MINUTES[duration.getSelectedItemPosition()];s.audio=audio.isChecked();s.segments=segments.isChecked();s.damaged=false;return s;
    }
}
