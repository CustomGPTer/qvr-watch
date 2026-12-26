// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.content;
import java.util.*;
public class Context {
    public Object manager;
    public Object getSystemService(String name){return manager;}
    public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){return null;}
    public ContentResolver resolver=new ContentResolver();
    public ContentResolver getContentResolver(){return resolver;}
    public static class Memory implements SharedPreferences,SharedPreferences.Editor {
        final Map<String,Object> data=new HashMap<>();
        public boolean full;
        public Editor edit(){return this;}
        public boolean contains(String k){return data.containsKey(k);}
        public String getString(String k,String d){return (String)data.getOrDefault(k,d);}
        @SuppressWarnings("unchecked") public Set<String> getStringSet(String k,Set<String> d){return (Set<String>)data.getOrDefault(k,d);}
        public Editor putString(String k,String v){data.put(k,v);return this;}
        public Editor putStringSet(String k,Set<String> v){data.put(k,v);return this;}
        public Editor putLong(String k,long v){data.put(k,v);return this;}
        public Editor remove(String k){data.remove(k);return this;}
        public boolean commit(){return !full;}public void apply(){}
    }
    public final Memory memory=new Memory();
    public SharedPreferences getSharedPreferences(String name,int mode){return memory;}
}
