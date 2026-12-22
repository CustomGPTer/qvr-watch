// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.app;
public class Service extends android.content.Context {
    public boolean stopped;
    public void stopSelf(int id){stopped=true;}
}
