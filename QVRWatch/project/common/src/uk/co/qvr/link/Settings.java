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
    /** The stored settings could not be read. Nothing may record until someone has checked and saved them. */
    public boolean damaged = false;
    public static final String DAMAGED = "Settings were damaged. Open Settings, check them and save.";
    public static final String NOT_SAVED = "Settings could not be saved. Try again.";
    private static final int DAMAGED_MINUTES = 60;
    public Settings() {}
    public Settings(JSONObject j) {
        camera=j.optString("camera",""); quality=j.optInt("quality",1);
        minutes=j.optInt("minutes",0); audio=j.optBoolean("audio",true);
        segments=j.optBoolean("segments",false); revision=j.optInt("revision",0);
        damaged=j.optBoolean("damaged",false);
    }
    /** True when every setting is there with the right type. Missing ones are never guessed. */
    public static boolean complete(JSONObject j) {
        return j!=null && j.opt("camera") instanceof String && j.opt("quality") instanceof Integer
            && j.opt("minutes") instanceof Integer && j.opt("audio") instanceof Boolean
            && j.opt("segments") instanceof Boolean && j.opt("revision") instanceof Integer;
    }
    /** Nothing stored is a new install and gets the defaults. Anything stored but unreadable is damaged. */
    public static Settings load(Context c) {
        SharedPreferences prefs=c.getSharedPreferences("watch",0);
        if (!prefs.contains("settings")) return new Settings();
        JSONObject j=null;
        try { j=new JSONObject(prefs.getString("settings","")); }
        catch (JSONException | ClassCastException e) { /* damaged */ }
        if (complete(j)) { Settings s=new Settings(j); if (!s.damaged && s.validate().isEmpty()) return s; }
        return salvage(j==null?new JSONObject():j);
    }
    /** Keeps what is still usable, with sound off and a time limit unless the stored value is certain. */
    private static Settings salvage(JSONObject j) {
        Settings s=new Settings();s.damaged=true;
        if (j.opt("camera") instanceof String && j.optString("camera").length()<=200) s.camera=j.optString("camera");
        if (j.opt("quality") instanceof Integer && Policy.validQuality(j.optInt("quality"))) s.quality=j.optInt("quality");
        s.minutes=j.opt("minutes") instanceof Integer && Policy.validDuration(j.optInt("minutes"))?j.optInt("minutes"):DAMAGED_MINUTES;
        s.audio=false;
        if (j.opt("segments") instanceof Boolean) s.segments=j.optBoolean("segments");
        if (j.opt("revision") instanceof Integer) s.revision=j.optInt("revision");
        return s;
    }
    public JSONObject json() {
        JSONObject j=new JSONObject();
        try { j.put("camera",camera).put("quality",quality).put("minutes",minutes).put("audio",audio).put("segments",segments).put("revision",revision); if(damaged)j.put("damaged",true); }
        catch (JSONException e) { throw new IllegalStateException(e); }
        return j;
    }
    /** True only once the settings are safely stored. A failed write puts the previous settings back. */
    public boolean save(Context c) {
        SharedPreferences prefs=c.getSharedPreferences("watch",0);
        String before=null;
        if (prefs.contains("settings")) try { before=prefs.getString("settings",""); } catch (ClassCastException e) { before=""; }
        if (prefs.edit().putString("settings",json().toString()).commit()) return true;
        SharedPreferences.Editor undo=prefs.edit();
        if (before==null) undo.remove("settings"); else undo.putString("settings",before);
        undo.commit();
        return false;
    }
    public String validate() {
        if (!Policy.validQuality(quality)) return "Choose Low, Medium or High";
        if (!Policy.validDuration(minutes)) return "Choose a supported duration";
        if (camera.length()>200) return "Invalid camera";
        return "";
    }
}
