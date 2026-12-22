// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.media;
public class MediaMetadataRetriever {
    public static String value;
    public void setDataSource(android.content.Context c,android.net.Uri u){}
    public String extractMetadata(int key){
        if(value==null)throw new IllegalStateException("Temporary metadata error");
        return value;
    }
    public void release(){}
}
