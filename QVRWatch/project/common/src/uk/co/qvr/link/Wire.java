// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
public final class Wire {
    public static final UUID SERVICE = UUID.fromString("35206c64-1f91-4eba-a40b-84c91773a509");
    public static final int VERSION = 1, MAX = 16384;
    private Wire() {}
    public static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (;;) {
            int b = in.read();
            if (b == -1) { if (out.size() == 0) return null; throw new EOFException("Incomplete packet"); }
            if (b == '\n') return out.toString("UTF-8");
            if (out.size() >= MAX) throw new IOException("Packet too large");
            out.write(b);
        }
    }
    public static void write(OutputStream out, String packet) throws IOException {
        byte[] b = packet.getBytes(StandardCharsets.UTF_8);
        if (b.length > MAX || packet.indexOf('\n') >= 0) throw new IOException("Invalid packet");
        synchronized (out) { out.write(b); out.write('\n'); out.flush(); }
    }
}
