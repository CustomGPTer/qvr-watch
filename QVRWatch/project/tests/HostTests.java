// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
import uk.co.qvr.link.Policy;
import uk.co.qvr.link.Wire;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class HostTests {
    static int checks;
    static void check(boolean b,String what){checks++;if(!b)throw new AssertionError(what);}
    static void throwsIo(Io op,String name)throws Exception{checks++;try{op.run();}catch(IOException e){return;}throw new AssertionError(name);}
    interface Io{void run()throws Exception;}
    static ByteArrayInputStream bytes(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    static String repeat(char c,int n){char[] a=new char[n];Arrays.fill(a,c);return new String(a);}
    public static void main(String[] args)throws Exception{
        check(Policy.RESERVE==262144000L,"250 MiB reserve");
        for(int percent=0;percent<=100;percent++)check(Policy.blockReason(2L*1024*1024*1024,percent).isEmpty()==(percent>10),"Battery threshold "+percent);
        check(Policy.blockReason(2L*1024*1024*1024,-1).isEmpty(),"Unknown battery is not mistaken for empty");
        check(!Policy.blockReason(Policy.RESERVE+Policy.HEADROOM,90).isEmpty(),"Reserve plus headroom blocks start");
        check(Policy.blockReason(Policy.RESERVE+Policy.HEADROOM+1,90).isEmpty(),"Boundary storage above reserve");
        for(long free:new long[]{-10,0,10,Policy.RESERVE,Policy.RESERVE+Policy.HEADROOM,Long.MAX_VALUE}){
            long budget=Policy.budget(free);check(budget>=0,"Nonnegative file budget");if(budget>0)check(free-budget==Policy.RESERVE+Policy.HEADROOM,"Budget leaves reserve and headroom");}
        for(int t:new int[]{0,1,5,15,30,60})check(Policy.validDuration(t),"Allowed duration "+t);
        for(int t:new int[]{-1,2,10,59,61,Integer.MAX_VALUE})check(!Policy.validDuration(t),"Reject invalid duration "+t);
        for(int q=-10;q<10;q++)check(Policy.validQuality(q)==(q>=0&&q<=2),"Quality validation");
        int[][] sizes={{1920,1080},{320,240},{3840,2160},{1280,720},{640,480}};
        check(Arrays.equals(Policy.size(sizes,0),new int[]{640,480}),"Low selects 480p");
        check(Arrays.equals(Policy.size(sizes,1),new int[]{1280,720}),"Medium selects 720p");
        check(Arrays.equals(Policy.size(sizes,2),new int[]{1920,1080}),"High selects 1080p");
        check(Arrays.equals(Policy.size(new int[][]{{1920,1080},{1280,720}},0),new int[]{1280,720}),"Unsupported Low falls back to smallest available");
        check(Arrays.equals(Policy.size(new int[][]{{720,1280},{480,640}},1),new int[]{720,1280}),"Portrait sensor sizes");
        check(Arrays.equals(Policy.size(new int[][]{{0,20},{640,480}},1),new int[]{640,480}),"Invalid entries skipped");
        checks++;try{Policy.size(new int[0][],1);throw new AssertionError("Empty sizes accepted");}catch(IllegalArgumentException good){}
        int[] original={640,480};int[] copy=Policy.size(new int[][]{original},1);copy[0]=1;check(original[0]==640,"Camera size result is independent");
        for(boolean reached:new boolean[]{false,true})for(boolean split:new boolean[]{false,true})for(String blocked:new String[]{"","Low battery"})check(Policy.rotate(reached,split,blocked)==(reached&&split&&blocked.isEmpty()),"Rollover never bypasses protection");
        check(Policy.elapsed(-1).equals("00:00:00"),"Negative elapsed");check(Policy.elapsed(3661000).equals("01:01:01"),"Elapsed hours");
        for(int sensor:new int[]{0,90,180,270})for(int rotation:new int[]{0,90,180,270}){
            int front=Policy.orientation(sensor,rotation,true),rear=Policy.orientation(sensor,rotation,false);
            check(front>=0&&front<360&&(front-rotation+360)%360==sensor,"Front display rotation");
            check(rear>=0&&rear<360&&(rear+rotation)%360==sensor,"Rear display rotation");
        }
        check(Policy.rate(30,15,30,33333334),"Accept normal 30 fps rounding");
        check(!Policy.rate(30,15,30,40000000),"Reject camera limited to 25 fps");
        check(Policy.rate(25,15,30,40000000),"Lower supported rate accepted");
        check(!Policy.rate(15,24,30,0),"Rejected rate outside AE bounds");
        check(!Policy.rate(60,30,60,0),"Avoid high-speed capture sessions");
        check(Policy.clock(false,5234,2000,3000)==0,"Idle timer clears immediately");
        check(Policy.clock(true,5234,2000,3000)==6234,"Interpolate one second locally");
        check(Policy.clock(true,5234,2000,1500)==5234,"Clock cannot move behind sample");
        check(Policy.clock(true,13,6000,6017)==30,"Resynchronise on next clip");
        check(Policy.current(1,1,"A","A","A"),"Confirmed connection allowed");
        check(!Policy.current(1,2,"A","B","A"),"Delayed watch A rejected after switch");
        check(!Policy.current(1,2,"A","A","A"),"Stale socket rejected even after switching back");
        check(!Policy.current(1,1,"A","B","A"),"Changed preference blocks old socket");
        check(!Policy.current(1,1,"B","B","A"),"Wrong remote device rejected");
        for(int diameter:new int[]{160,192,240,320,360,480,540}){
            int margin=Policy.roundInset(diameter);
            check(Math.hypot(diameter/2.0-margin,diameter/2.0-margin)<=diameter/2.0,"Round controls remain inside circle");
        }
        check(Policy.result(false,true,false,false,false)==Policy.Result.CANCELLED,"Cancel startup");
        check(Policy.result(false,false,true,false,false)==Policy.Result.STOPPED,"Stop between clips");
        check(Policy.result(false,false,false,false,false)==Policy.Result.IDLE,"Idle Stop never claims a save");
        check(Policy.result(true,false,false,false,true)==Policy.Result.PENDING,"Publication failed with URI retained");
        check(Policy.result(true,false,false,false,false)==Policy.Result.FAILED,"Save failed without URI");
        check(Policy.result(true,false,false,true,false)==Policy.Result.SAVED,"Only published file is saved");
        check(!Policy.Result.PENDING.ok()&&!Policy.Result.FAILED.ok()&&!Policy.Result.CANCELLED.ok(),"No false positive save ACK");
        for(String packet:new String[]{"{}","{\"op\":\"start\"}","Camera 2 · 720 × 1280","",repeat('x',Wire.MAX)}){
            ByteArrayOutputStream out=new ByteArrayOutputStream();Wire.write(out,packet);ByteArrayInputStream in=new ByteArrayInputStream(out.toByteArray());check(packet.equals(Wire.read(in)),"Exact wire roundtrip");check(Wire.read(in)==null,"Clean EOF");}
        throwsIo(()->Wire.read(bytes("partial")),"Partial packet rejected");
        throwsIo(()->Wire.read(bytes(repeat('x',Wire.MAX+1)+"\n")),"Oversized input rejected");
        throwsIo(()->Wire.write(new ByteArrayOutputStream(),repeat('x',Wire.MAX+1)),"Oversized output rejected");
        throwsIo(()->Wire.write(new ByteArrayOutputStream(),"one\ntwo"),"Newline injection rejected");
        throwsIo(()->Wire.write(new ByteArrayOutputStream(),repeat('£',Wire.MAX/2+1)),"UTF-8 byte limit enforced");
        InputStream chopped=new FilterInputStream(bytes("first\nsecond\n")){public int read(byte[] b,int off,int len)throws IOException{return super.read(b,off,Math.min(len,1));}};
        check(Wire.read(chopped).equals("first"),"First frame boundary");check(Wire.read(chopped).equals("second"),"Second frame boundary");check(Wire.read(chopped)==null,"Multiple frame EOF");
        // Exercise the production framing through actual duplex sockets, including reconnect.
        try(ServerSocket server=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
            final Throwable[] failed={null};Thread peer=new Thread(()->{try{for(int connection=0;connection<2;connection++)try(Socket s=server.accept()){s.setSoTimeout(3000);for(int i=0;i<50;i++){String frame=Wire.read(s.getInputStream());Wire.write(s.getOutputStream(),"ack:"+frame);}}}catch(Throwable e){failed[0]=e;}});peer.start();
            for(int connection=0;connection<2;connection++)try(Socket s=new Socket(InetAddress.getLoopbackAddress(),server.getLocalPort())){s.setSoTimeout(3000);for(int i=0;i<50;i++){String request="request-"+connection+"-"+i+"-£";Wire.write(s.getOutputStream(),request);check(Wire.read(s.getInputStream()).equals("ack:"+request),"Duplex framing and reconnect");}}
            peer.join(5000);check(!peer.isAlive(),"Duplex peer exited");if(failed[0]!=null)throw new AssertionError(failed[0]);
        }
        System.out.println("PASS: "+checks+" host assertions (production Policy and Wire, including duplex framing/reconnect)");
    }
}
