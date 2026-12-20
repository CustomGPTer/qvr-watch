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
        a.getWindow().getDecorView().setSystemUiVisibility(0);
        a.getWindow().setBackgroundDrawableResource(android.R.color.black);
        ScrollView sc=new ScrollView(a);sc.setBackgroundColor(BG);sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(a);root.setOrientation(1);
        int side=watch&&a.getResources().getConfiguration().isScreenRound()?28:watch?12:24;
        root.setPadding(dp(a,side),dp(a,watch?24:28),dp(a,side),dp(a,watch?32:24));sc.addView(root);
        a.setContentView(sc); TextView heading=text(a,title,watch?18:27);heading.setTypeface(null,Typeface.BOLD);root.addView(heading);return root;
    }
    public static TextView text(Context c,String t,int size) {
        TextView v=new TextView(c);v.setText(t);v.setTextColor(TEXT);v.setTextSize(size);v.setGravity(Gravity.CENTER);v.setPadding(0,dp(c,6),0,dp(c,6));return v;
    }
    public static GradientDrawable bg(int color,int radius) { GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d; }
    public static Button button(Context c,LinearLayout parent,String t,View.OnClickListener action) {
        Button b=new Button(c);b.setText(t);b.setTextColor(TEXT);b.setTextSize(15);b.setAllCaps(false);b.setMinHeight(dp(c,48));b.setBackground(bg(PANEL,dp(c,14)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,8);lp.bottomMargin=dp(c,4);parent.addView(b,lp);b.setOnClickListener(action);return b;
    }
    public static void primary(Button b,boolean stop) { b.setBackground(bg(stop?RED:GREEN,dp(b.getContext(),18)));b.setTextSize(21);b.setMinHeight(dp(b.getContext(),64)); }
    public static void note(Context c,LinearLayout p,String t) { TextView v=text(c,t,12);v.setTextColor(MUTED);p.addView(v); }
    public static void toast(Context c,String t) { Toast.makeText(c,t,Toast.LENGTH_LONG).show(); }
}
