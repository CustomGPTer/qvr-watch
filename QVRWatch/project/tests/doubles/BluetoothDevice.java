// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.bluetooth;
import java.util.concurrent.*;
public class BluetoothDevice {
    public static final CountDownLatch entering=new CountDownLatch(1),resume=new CountDownLatch(1);
    public static BluetoothSocket attempt;
    public final String address;
    public BluetoothDevice(String address){this.address=address;}
    public String getAddress(){return address;}
    public String getName(){return "Test "+address;}
    public int getBondState(){return 12;}
    public BluetoothSocket createRfcommSocketToServiceRecord(java.util.UUID uuid)throws Exception{
        entering.countDown();resume.await(3,TimeUnit.SECONDS);
        return attempt=new BluetoothSocket(this);
    }
}
