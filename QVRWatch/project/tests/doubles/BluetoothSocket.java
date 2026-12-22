// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.bluetooth;
import java.io.*;
public class BluetoothSocket {
    public final ByteArrayOutputStream out=new ByteArrayOutputStream();
    public final BluetoothDevice device;
    public boolean connected,closed;
    public BluetoothSocket(BluetoothDevice d){device=d;}
    public BluetoothDevice getRemoteDevice(){return device;}
    public boolean isConnected(){return connected&&!closed;}
    public void connect(){connected=true;}
    public OutputStream getOutputStream(){return out;}
    public InputStream getInputStream(){return new ByteArrayInputStream(new byte[0]);}
    public void close(){closed=true;}
}
