// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.os;
public class Environment {
    public static String DIRECTORY_MOVIES="Movies";
    public static java.io.File getExternalStorageDirectory(){return new java.io.File(".");}
}
