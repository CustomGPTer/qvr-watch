// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package android.content;
import android.net.Uri;
import android.database.Cursor;
public class ContentResolver {
    public int deleted,published,serial;
    public boolean fail,pending=true;
    public Uri insert(Uri u,ContentValues values){return Uri.parse(u.toString()+"/"+(++serial));}
    public int delete(Uri u,String selection,String[] args){deleted++;return 1;}
    public int update(Uri u,ContentValues values,String selection,String[] args){
        if(fail)throw new IllegalStateException("MediaStore write failed");
        published++;return 1;
    }
    public Cursor query(Uri u,String[] columns,String clause,String[] args,String order){
        return new Cursor(){
            public boolean moveToFirst(){return true;}
            public int getInt(int index){return pending?1:0;}
            public void close(){}
        };
    }
}
