// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.provider;
public class MediaStore {
    public static class Video {
        public static class Media {
            public static android.net.Uri getContentUri(String v){return android.net.Uri.parse("content://video");}
        }
    }
}
