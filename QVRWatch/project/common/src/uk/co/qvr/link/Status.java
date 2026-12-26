// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;
import org.json.*;
/** Checks a whole watch status before the phone trusts it. */
public final class Status {
    private Status() {}
    public static boolean valid(JSONObject j) {
        if (j==null || !(j.opt("recording") instanceof Boolean) || !(j.opt("starting") instanceof Boolean)) return false;
        for (String key : new String[]{"capture","result","message","resolution"})
            if (j.has(key) && !(j.opt(key) instanceof String)) return false;
        for (String key : new String[]{"elapsed","battery","free"})
            if (!(j.opt(key) instanceof Number)) return false;
        if (!Settings.complete(j.optJSONObject("settings"))) return false;
        JSONArray cameras=j.optJSONArray("cameras");
        if (cameras==null) return false;
        for (int i=0;i<cameras.length();i++) {
            JSONObject camera=cameras.optJSONObject(i);
            if (camera==null || !(camera.opt("id") instanceof String) || camera.optString("id").isEmpty()
                || !(camera.opt("label") instanceof String)) return false;
        }
        return true;
    }
}
