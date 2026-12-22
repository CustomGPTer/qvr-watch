// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.database;
public interface Cursor extends java.io.Closeable { boolean moveToFirst(); int getInt(int index); void close(); }
