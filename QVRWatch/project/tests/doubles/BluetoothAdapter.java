// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.bluetooth;
public class BluetoothAdapter {
    public boolean isEnabled(){return true;}
    public BluetoothDevice getRemoteDevice(String a){return new BluetoothDevice(a);}
}
