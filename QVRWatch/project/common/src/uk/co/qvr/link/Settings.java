// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;
import android.content.*;
import org.json.*;
public final class Settings {
    public String camera = "";
    public int quality = 1, minutes = 0, revision = 0;
    public boolean audio = true, segments = false;
    public Settings() {}
    public Settings(JSONObject j) {
        camera=j.optString("camera",""); quality=j.optInt("quality",1);
        minutes=j.optInt("minutes",0); audio=j.optBoolean("audio",true);
        segments=j.optBoolean("segments",false); revision=j.optInt("revision",0);
    }
    public static Settings load(Context c) {
        try { return new Settings(new JSONObject(c.getSharedPreferences("watch",0).getString("settings","{}"))); }
        catch (JSONException e) { return new Settings(); }
    }
    public JSONObject json() {
        JSONObject j=new JSONObject();
        try { j.put("camera",camera).put("quality",quality).put("minutes",minutes).put("audio",audio).put("segments",segments).put("revision",revision); }
        catch (JSONException e) { throw new IllegalStateException(e); }
        return j;
    }
    public void save(Context c) { c.getSharedPreferences("watch",0).edit().putString("settings",json().toString()).apply(); }
    public String validate() {
        if (!Policy.validQuality(quality)) return "Choose Low, Medium or High";
        if (!Policy.validDuration(minutes)) return "Choose a supported duration";
        if (camera.length()>200) return "Invalid camera";
        return "";
    }
}
