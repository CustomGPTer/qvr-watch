// SPDX-License-Identifier: GPL-3.0-only
// QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.co.qvr.link;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;
public final class Ui {
    public static final int BG=Color.rgb(13,19,18), PANEL=Color.rgb(27,38,35), GREEN=Color.rgb(19,111,78), RED=Color.rgb(166,42,48), TEXT=Color.rgb(241,246,243), MUTED=Color.rgb(172,190,179);
    public static int dp(Context c,int x) { return (int)(x*c.getResources().getDisplayMetrics().density+.5f); }
    public static LinearLayout screen(Activity a,String title, boolean watch) {
        a.getWindow().setStatusBarColor(BG); a.getWindow().setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=30) a.getWindow().setDecorFitsSystemWindows(false);
        else a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                |View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        a.getWindow().setBackgroundDrawableResource(android.R.color.black);
        ScrollView sc=new ScrollView(a);sc.setBackgroundColor(BG);sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(a);root.setOrientation(1);
        int side=dp(a,watch?10:24);
        root.setPadding(side,dp(a,watch?10:28),side,dp(a,watch?12:24));
        sc.addView(root);
        sc.setOnApplyWindowInsetsListener((v,insets)->{
            int l,t,r,b;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()
                        |WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                l=i.left;t=i.top;r=i.right;b=i.bottom;
            } else {
                l=insets.getSystemWindowInsetLeft();t=insets.getSystemWindowInsetTop();
                r=insets.getSystemWindowInsetRight();b=insets.getSystemWindowInsetBottom();
                DisplayCutout cut=insets.getDisplayCutout();
                if(cut!=null){
                    l=Math.max(l,cut.getSafeInsetLeft());t=Math.max(t,cut.getSafeInsetTop());
                    r=Math.max(r,cut.getSafeInsetRight());b=Math.max(b,cut.getSafeInsetBottom());
                }
            }
            if(insets.isRound()||a.getResources().getConfiguration().isScreenRound()){
                int margin=Policy.roundInset(Math.min(v.getWidth(),v.getHeight()));
                l=Math.max(l,margin);r=Math.max(r,margin);
                t=Math.max(t,margin);b=Math.max(b,margin);
            }
            v.setPadding(l,t,r,b);
            return insets;
        });
        sc.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot)v.requestApplyInsets();
        });
        a.setContentView(sc); TextView heading=text(a,title,watch?18:27);heading.setTypeface(null,Typeface.BOLD);root.addView(heading);return root;
    }
    public static TextView text(Context c,String t,int size) {
        TextView v=new TextView(c);v.setText(t);v.setTextColor(TEXT);v.setTextSize(size);v.setGravity(Gravity.CENTER);v.setPadding(0,dp(c,6),0,dp(c,6));return v;
    }
    public static void fitTimer(TextView t,int maxSize) {
        // One line, measured against the real width. A scrolling line is never too long, so it was cut off instead of shrunk.
        t.setMaxLines(1);t.setHorizontallyScrolling(false);t.setAutoSizeTextTypeUniformWithConfiguration(10,maxSize,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    public static GradientDrawable bg(int color,int radius) { GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d; }
    public static Button button(Context c,LinearLayout parent,String t,View.OnClickListener action) {
        Button b=new Button(c);b.setText(t);b.setTextColor(TEXT);b.setTextSize(15);b.setAllCaps(false);b.setMinHeight(dp(c,48));b.setBackground(bg(PANEL,dp(c,14)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,8);lp.bottomMargin=dp(c,4);parent.addView(b,lp);b.setOnClickListener(action);return b;
    }
    public static void primary(Button b,boolean stop) { b.setBackground(bg(stop?RED:GREEN,dp(b.getContext(),18)));b.setTextSize(21);b.setMinHeight(dp(b.getContext(),64)); }
    public static void note(Context c,LinearLayout p,String t) { TextView v=text(c,t,12);v.setTextColor(MUTED);p.addView(v); }
    /** Opens Bluetooth settings, or says where to look on a device that has no such screen. */
    public static void bluetoothSettings(Activity a) {
        for(String action:new String[]{android.provider.Settings.ACTION_BLUETOOTH_SETTINGS,android.provider.Settings.ACTION_SETTINGS})try{
            a.startActivity(new Intent(action));
            if(android.provider.Settings.ACTION_SETTINGS.equals(action))toast(a,Str.t(R.string.pair_in_device_settings));
            return;
        }catch(ActivityNotFoundException|SecurityException unavailable){}
        toast(a,Str.t(R.string.pair_in_device_settings));
    }
    public static void toast(Context c,String t) { Toast.makeText(c,t,Toast.LENGTH_LONG).show(); }
}
