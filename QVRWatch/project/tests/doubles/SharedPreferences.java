// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.content;
import java.util.Set;
public interface SharedPreferences {
    String getString(String k,String d); Set<String> getStringSet(String k,Set<String> d);
    boolean contains(String key);
    Editor edit();
    interface Editor {
        Editor putString(String key,String v);Editor putLong(String key,long value);
        Editor putStringSet(String key,Set<String> v);Editor remove(String key);boolean commit();void apply();
    }
}
