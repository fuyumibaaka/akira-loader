package com.akira.loader;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared persistent bottom navigation for Home, Info and Settings screens. */
public final class BottomNavigationBar {
    private BottomNavigationBar() {}
    private static int dp(Activity a, float v) { return (int)(v * a.getResources().getDisplayMetrics().density + 0.5f); }
    public static void attach(final Activity activity, LinearLayout root, int selected, final ThemeManager.Palette p) {
        LinearLayout bar = new LinearLayout(activity);
        bar.setTag("akira-bottom-navigation");
        bar.setGravity(Gravity.CENTER); bar.setPadding(dp(activity,8), dp(activity,6), dp(activity,8), dp(activity,8));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(p.dark ? Color.argb(204,20,20,25) : Color.argb(245,255,255,255)); bg.setCornerRadius(dp(activity,24)); bg.setStroke(dp(activity,1), p.dark ? Color.argb(26,255,255,255) : p.outline); bar.setBackground(bg); if (android.os.Build.VERSION.SDK_INT >= 21) bar.setElevation(dp(activity,10));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(activity,72)); bp.setMargins(dp(activity,20), dp(activity,8), dp(activity,20), dp(activity,20)); root.addView(bar,bp);
        String[] labels = {
            Lang.t(activity, "Beranda", "Home"),
            Lang.t(activity, "Info", "Info"),
            Lang.t(activity, "Pengaturan", "Settings")
        };
        int[] kinds = {DashboardIconView.HOME, DashboardIconView.ANDROID, DashboardIconView.SETTINGS};
        for(int i=0;i<3;i++){ final int index=i; int tint=i==selected?p.primary:p.secondaryText;
            LinearLayout item=new LinearLayout(activity); item.setOrientation(LinearLayout.VERTICAL); item.setGravity(Gravity.CENTER);
            if (i == selected) { GradientDrawable active = new GradientDrawable(); active.setColor(Color.argb(26,255,255,255)); active.setCornerRadius(dp(activity,16)); item.setBackground(active); }
            DashboardIconView icon=new DashboardIconView(activity,kinds[i],i==selected ? (p.dark ? Color.WHITE : p.primary) : p.secondaryText); item.addView(icon,new LinearLayout.LayoutParams(dp(activity,22),dp(activity,22)));
            TextView label=new TextView(activity); label.setText(labels[i]); label.setTextSize(11); label.setTypeface(android.graphics.Typeface.DEFAULT,i==selected?1:0); label.setTextColor(i==selected && p.dark ? Color.WHITE : tint); label.setGravity(Gravity.CENTER); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(activity,3); item.addView(label,lp);
            bar.addView(item,new LinearLayout.LayoutParams(0,-1,1));
            item.setOnClickListener(new View.OnClickListener(){ @Override public void onClick(View v){ Class<?> target=index==0?DashboardActivity.class:index==1?MainActivity.class:SettingsActivity.class; if(activity.getClass()==target)return; Intent in=new Intent(activity,target); in.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT); activity.startActivity(in); activity.overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out); }});
        }
    }

    public static void update(LinearLayout root, int selected, ThemeManager.Palette p) {
        if (root == null) return;
        View found = root.findViewWithTag("akira-bottom-navigation");
        if (!(found instanceof LinearLayout)) return;
        LinearLayout bar = (LinearLayout)found;
        String[] labels = {
            Lang.t(root.getContext(), "Beranda", "Home"),
            Lang.t(root.getContext(), "Info", "Info"),
            Lang.t(root.getContext(), "Pengaturan", "Settings")
        };
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.dark ? Color.argb(204,20,20,25) : Color.argb(245,255,255,255));
        bg.setCornerRadius(dp((Activity)root.getContext(),24));
        bg.setStroke(dp((Activity)root.getContext(),1), p.dark ? Color.argb(26,255,255,255) : p.outline);
        bar.setBackground(bg);
        for (int i=0; i<bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout item = (LinearLayout)child;
            boolean active = i == selected;
            int tint = active && p.dark ? Color.WHITE : (active ? p.primary : p.secondaryText);
            GradientDrawable activeBg = new GradientDrawable();
            activeBg.setColor(active ? Color.argb(26,255,255,255) : Color.TRANSPARENT);
            activeBg.setCornerRadius(dp((Activity)root.getContext(),16));
            item.setBackground(activeBg);
            if (item.getChildCount() > 0 && item.getChildAt(0) instanceof DashboardIconView) {
                ((DashboardIconView)item.getChildAt(0)).setTint(tint);
            }
            if (item.getChildCount() > 1 && item.getChildAt(1) instanceof TextView) {
                TextView label = (TextView)item.getChildAt(1);
                if (i < labels.length) label.setText(labels[i]);
                label.setTextColor(tint);
                label.setTypeface(android.graphics.Typeface.DEFAULT, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
        }
    }
}
