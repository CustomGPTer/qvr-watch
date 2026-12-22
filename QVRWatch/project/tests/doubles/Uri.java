// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.net;
public class Uri {
    private final String value;
    private Uri(String v){value=v;}
    public static Uri parse(String s){return new Uri(s);}
    public String toString(){return value;}
    public int hashCode(){return value.hashCode();}
    public boolean equals(Object o){return o instanceof Uri&&value.equals(o.toString());}
}
