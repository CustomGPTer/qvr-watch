// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.watch;
import android.content.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.*;
import android.util.*;
import org.json.*;
import java.util.*;
import uk.co.qvr.link.*;
final class Cameras {
    static JSONArray list(Context c) {
        JSONArray a=new JSONArray();CameraManager m=(CameraManager)c.getSystemService(Context.CAMERA_SERVICE);
        try { for(String id:m.getCameraIdList()) {
            if(a.length()==2)break;
            CameraCharacteristics ch=m.getCameraCharacteristics(id);
            StreamConfigurationMap map=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if(map==null||map.getOutputSizes(MediaRecorder.class)==null)continue;
            Integer facing=ch.get(CameraCharacteristics.LENS_FACING);
            String where=facing!=null&&facing==CameraCharacteristics.LENS_FACING_FRONT?"front":facing!=null&&facing==CameraCharacteristics.LENS_FACING_BACK?"outward":"camera";
            JSONObject j=new JSONObject();j.put("id",id).put("label","Camera "+(a.length()+1)+" ("+where+")");a.put(j);
        }}catch(Exception ignored){}
        return a;
    }
    static boolean contains(JSONArray a,String id) { for(int i=0;i<a.length();i++)if(a.optJSONObject(i).optString("id").equals(id))return true;return false; }
    static int[] size(CameraCharacteristics ch,int quality) {
        StreamConfigurationMap map=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] sizes=map==null?null:map.getOutputSizes(MediaRecorder.class);
        if(sizes==null)throw new IllegalArgumentException("Camera cannot record video");
        ArrayList<int[]> supported=new ArrayList<int[]>();
        // Filter against an actual H.264 encoder as well as the camera HAL.
        MediaCodecList codecs=new MediaCodecList(MediaCodecList.REGULAR_CODECS);
        for(Size s:sizes) {
            boolean encoded=false;
            for(MediaCodecInfo info:codecs.getCodecInfos())if(info.isEncoder()) {
                try { MediaCodecInfo.VideoCapabilities v=info.getCapabilitiesForType("video/avc").getVideoCapabilities();
                    if(v!=null&&v.isSizeSupported(s.getWidth(),s.getHeight())){encoded=true;break;}
                }catch(Exception ignored){}
            }
            if(encoded)supported.add(new int[]{s.getWidth(),s.getHeight()});
        }
        return Policy.size(supported.toArray(new int[0][]),quality);
    }
    static Range<Integer> fps(CameraCharacteristics ch) {
        Range<Integer>[] ranges=ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
        Range<Integer> best=null;int score=Integer.MAX_VALUE;
        if(ranges!=null)for(Range<Integer> r:ranges){int n=Math.abs(r.getUpper()-30)*10+Math.abs(r.getLower()-15);if(n<score){score=n;best=r;}}
        return best;
    }
}
