// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;

public final class Policy {
    public static final long RESERVE = 250L * 1024 * 1024;
    public static final long HEADROOM = 8L * 1024 * 1024;
    public static final int[] MINUTES = {0, 1, 5, 15, 30, 60};
    private Policy() {}
    public static boolean validDuration(int v) {
        for (int x : MINUTES) if (v == x) return true;
        return false;
    }
    public static boolean validQuality(int q) { return q >= 0 && q <= 2; }
    public static String blockReason(long free, int battery) {
        if (battery >= 0 && battery <= 10) return "Battery is 10% or lower";
        if (free <= RESERVE + HEADROOM) return "Less than 250 MB plus recording headroom available";
        return "";
    }
    public static int desiredHeight(int q) { return q == 0 ? 480 : q == 2 ? 1080 : 720; }
    // Prefer the largest resolution at/below the request; use the smallest if all exceed it.
    public static int[] size(int[][] supported, int quality) {
        if (supported == null || supported.length == 0) throw new IllegalArgumentException("No recording sizes");
        long best = -1, smallest = Long.MAX_VALUE;
        int[] selected = null, fallback = null;
        for (int[] s : supported) {
            if (s == null || s.length < 2 || s[0] <= 0 || s[1] <= 0) continue;
            long area = (long)s[0] * s[1];
            if (area < smallest) { smallest = area; fallback = s; }
            if (Math.min(s[0],s[1]) <= desiredHeight(quality) && area > best) { best = area; selected = s; }
        }
        if (fallback == null) throw new IllegalArgumentException("No valid recording sizes");
        int[] s = selected == null ? fallback : selected;
        return new int[]{s[0],s[1]};
    }
    public static long budget(long free) { return Math.max(0, free - RESERVE - HEADROOM); }
    public static boolean rotate(boolean limitReached, boolean segments, String blocked) {
        return limitReached && segments && blocked.isEmpty();
    }
    public static String elapsed(long ms) {
        long s = Math.max(0,ms / 1000);
        return String.format(java.util.Locale.UK,"%02d:%02d:%02d",s/3600,(s/60)%60,s%60);
    }

    public static long clock(boolean recording,long elapsed,long sampled,long now) {
        return recording ? Math.max(0,elapsed)+(sampled<=0?0:Math.max(0,now-sampled)) : 0;
    }
    public static int orientation(int sensor, int display, boolean front) {
        return (sensor + (front ? display : -display) + 360) % 360;
    }
    public static boolean rate(int fps, int low, int high, long minimumNanos) {
        return fps>0 && fps<=30 && low<=fps && fps<=high
            && (minimumNanos<=0 || minimumNanos <= Math.round(1e9/fps)+1);
    }
    public static int roundInset(int diameter) {
        return (int)Math.ceil((1.0-Math.sqrt(0.5))*diameter/2.0);
    }
    public static boolean current(long attempt,long generation,String expected,String selected,String actual){
        return attempt==generation && !expected.isEmpty() && expected.equals(selected) && expected.equals(actual);
    }
    public enum Result {
        SAVED("Saved"), CANCELLED("Cancelled before recording started"),
        PENDING("Pending recovery · open Recordings"), FAILED("Recording could not be saved"),
        STOPPED("Stopped between clips"), IDLE("No recording in progress");
        public final String text;
        Result(String text){this.text=text;}
        public boolean ok(){return this==SAVED || this==STOPPED;}
    }
    public static Result result(boolean hadRecording, boolean starting, boolean between, boolean published, boolean pending){
        if(pending)return Result.PENDING;
        if(hadRecording)return published?Result.SAVED:Result.FAILED;
        if(starting)return Result.CANCELLED;
        return between?Result.STOPPED:Result.IDLE;
    }
}
