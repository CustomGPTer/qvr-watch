// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.os;
public class Handler {
    public Handler(){} public Handler(Looper looper){}
    public Runnable queued;
    public boolean post(Runnable r){return true;}
    public boolean postDelayed(Runnable r,long delay){queued=r;return true;}
}
