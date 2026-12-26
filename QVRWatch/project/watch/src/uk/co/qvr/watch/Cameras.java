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
    static JSONArray list(Context c) { return list(c,new boolean[1]); }
    /** One camera that cannot be read does not hide the others. whole[0] is true only if every camera was read. */
    static JSONArray list(Context c,boolean[] whole) {
        JSONArray a=new JSONArray();CameraManager m=(CameraManager)c.getSystemService(Context.CAMERA_SERVICE);
        String[] ids;whole[0]=false;
        try{ids=m.getCameraIdList();}catch(Exception e){return a;}
        whole[0]=true;
        for(String id:ids)try{
            if(a.length()==2)break;
            CameraCharacteristics ch=m.getCameraCharacteristics(id);
            StreamConfigurationMap map=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if(map==null||map.getOutputSizes(MediaRecorder.class)==null)continue;
            Integer facing=ch.get(CameraCharacteristics.LENS_FACING);
            String where=facing!=null&&facing==CameraCharacteristics.LENS_FACING_FRONT?"front":facing!=null&&facing==CameraCharacteristics.LENS_FACING_BACK?"outward":"camera";
            JSONObject j=new JSONObject();j.put("id",id).put("label","Camera "+(a.length()+1)+" ("+where+")");a.put(j);
        }catch(Exception e){whole[0]=false;}
        return a;
    }
    /** Looks again, keeping the cameras already known if some cannot be read just now. */
    static JSONArray newer(Context c,JSONArray known){
        boolean[] whole=new boolean[1];JSONArray now=list(c,whole);
        return whole[0]||now.length()>known.length()?now:known;
    }
    static boolean contains(JSONArray a,String id) { for(int i=0;i<a.length();i++)if(a.optJSONObject(i).optString("id").equals(id))return true;return false; }
    /** Picks the first camera when the chosen one is really gone. A camera that is only busy keeps its place. */
    static void choose(Context c,JSONArray a,boolean whole,Settings s){
        if(s.damaged||!whole||a.length()==0||contains(a,s.camera))return;
        String before=s.camera;s.camera=a.optJSONObject(0).optString("id");s.revision++;
        if(!s.save(c)){s.camera=before;s.revision--;}
    }
    static final class Profile {
        final int w,h,rate,bitrate;
        final Range<Integer> range;
        Profile(Size size,int fps,int bits,Range<Integer> ae){
            w=size.getWidth();h=size.getHeight();rate=fps;bitrate=bits;range=ae;
        }
        String label(){return w+" × "+h+" · "+rate+" fps";}
    }
    private static Range<Integer> range(Range<Integer>[] ranges,int rate,long minimum){
        Range<Integer> best=null;
        if(ranges!=null)for(Range<Integer> r:ranges){
            if(!Policy.rate(rate,r.getLower(),r.getUpper(),minimum))continue;
            if(best==null||r.getUpper()<best.getUpper()
                    ||(r.getUpper().equals(best.getUpper())&&r.getLower()>best.getLower()))best=r;
        }
        return best;
    }
    private static int bitrate(List<MediaCodecInfo.VideoCapabilities> encoders,Size size,int rate){
        for(MediaCodecInfo.VideoCapabilities cap:encoders)try{
            if(cap.areSizeAndRateSupported(size.getWidth(),size.getHeight(),rate)){
                long pixels=(long)size.getWidth()*size.getHeight();
                return cap.getBitrateRange().clamp((int)Math.max(500000,Math.min(10000000,pixels*4)));
            }
        }catch(IllegalArgumentException ignored){}
        return 0;
    }
    static ArrayList<Profile> profiles(CameraCharacteristics ch,int quality){
        StreamConfigurationMap map=ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size[] sizes=map==null?null:map.getOutputSizes(MediaRecorder.class);
        if(sizes==null)throw new IllegalArgumentException("Camera cannot record video");
        Range<Integer>[] ranges=ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
        ArrayList<MediaCodecInfo.VideoCapabilities> encoders=new ArrayList<>();
        for(MediaCodecInfo codec:new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()){
            if(!codec.isEncoder())continue;
            try{
                MediaCodecInfo.CodecCapabilities caps=codec.getCapabilitiesForType("video/avc");
                for(int color:caps.colorFormats)if(color==MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface){
                    encoders.add(caps.getVideoCapabilities());break;
                }
            }catch(IllegalArgumentException ignored){}
        }
        TreeSet<Integer> rates=new TreeSet<>(Collections.reverseOrder());
        Collections.addAll(rates,30,25,24,20,15);
        if(ranges!=null)for(Range<Integer> r:ranges){rates.add(r.getUpper());rates.add(r.getLower());}
        ArrayList<Profile> supported=new ArrayList<>();
        ArrayList<int[]> dimensions=new ArrayList<>();
        for(Size size:sizes){
            long minimum;
            try{minimum=map.getOutputMinFrameDuration(MediaRecorder.class,size);}
            catch(IllegalArgumentException ignored){continue;}
            for(int fps:rates){
                Range<Integer> ae=range(ranges,fps,minimum);
                if(ae==null)continue;
                int bits=bitrate(encoders,size,fps);
                if(bits<=0)continue;
                dimensions.add(new int[]{size.getWidth(),size.getHeight()});
                supported.add(new Profile(size,fps,bits,ae));
            }
        }
        if(supported.isEmpty())throw new IllegalArgumentException("No compatible H.264 size and frame rate");
        int[] preferred=Policy.size(dimensions.toArray(new int[0][]),quality);
        ArrayList<Profile> options=new ArrayList<>();
        Profile smaller=null;
        for(Profile profile:supported){
            if(profile.w==preferred[0]&&profile.h==preferred[1]){
                if(options.isEmpty()||options.size()==1&&profile.rate<options.get(0).rate)options.add(profile);
            }else if((long)profile.w*profile.h<(long)preferred[0]*preferred[1]
                    &&(smaller==null||profile.w*profile.h>smaller.w*smaller.h))smaller=profile;
        }
        if(smaller!=null)options.add(smaller);
        return options;
    }
    static int orientation(Context context,CameraCharacteristics ch){
        Integer sensor=ch.get(CameraCharacteristics.SENSOR_ORIENTATION);
        Integer facing=ch.get(CameraCharacteristics.LENS_FACING);
        android.view.WindowManager wm=(android.view.WindowManager)context.getSystemService(Context.WINDOW_SERVICE);
        int display=wm.getDefaultDisplay().getRotation()*90;
        return Policy.orientation(sensor==null?0:sensor,display,facing!=null&&facing==CameraCharacteristics.LENS_FACING_FRONT);
    }
}
