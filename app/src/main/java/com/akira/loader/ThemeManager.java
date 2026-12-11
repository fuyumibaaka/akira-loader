package com.akira.loader;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.os.Build;

/** Shared palette used by both the dashboard and the detail screen. */
public final class ThemeManager {
    public static final String PREFS = "lua_loader_appearance";
    public static final String KEY_THEME = "theme_mode";
    public static final String KEY_AMOLED = "amoled";
    public static final String KEY_DYNAMIC = "dynamic_color";
    public static final String KEY_ACCENT = "accent";

    private static final String[] ACCENT_KEYS = {
        "VINE", "OCEAN", "TEAL", "VIOLET", "ROSE", "SUNSET", "GOLD", "OCEAN_GLASS"
    };
    private static final float[] ACCENT_HUES = {
        92f, 212f, 176f, 268f, 340f, 22f, 46f, 190f
    };

    private ThemeManager() { }

    public static final class Palette {
        public boolean dark;
        public boolean amoled;
        public int background;
        public int card;
        public int raisedCard;
        public int text;
        public int secondaryText;
        public int primary;
        public int onPrimary;
        public int outline;
        public int tonalButton;
        public int error;
        public int success;
        public int offlineCard;
        public int onlineCard;
    }

    public static Palette get(Context context) {
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // One-time migration to the supplied HTML palette. This corrects the previous
        // Ocean default while keeping later user-selected colors untouched.
        if (!prefs.getBoolean("akira_html_palette_migrated", false)) {
            android.content.SharedPreferences.Editor migration = prefs.edit()
                .putString(KEY_ACCENT, "GOLD")
                .putBoolean(KEY_DYNAMIC, false)
                .putBoolean("akira_html_palette_migrated", true);
            if (!prefs.contains(KEY_THEME)) migration.putString(KEY_THEME, "DARK");
            migration.apply();
        }
        String mode = prefs.getString(KEY_THEME, "DARK");
        boolean dynamic = prefs.getBoolean(KEY_DYNAMIC, false);
        boolean useAmoled = prefs.getBoolean(KEY_AMOLED, false);
        String accent = prefs.getString(KEY_ACCENT, "GOLD");

        Palette p = new Palette();
        p.dark = isDark(context, mode);
        p.amoled = p.dark && useAmoled;

        if (p.dark) {
            // Exact HTML base: #0a0c10, with a top-right #1a1f2e glow.
            p.background = p.amoled ? Color.BLACK : Color.rgb(10, 12, 16);
            p.card = p.amoled ? Color.rgb(16, 16, 16) : Color.rgb(22, 24, 29);
            p.raisedCard = p.amoled ? Color.rgb(23, 23, 23) : Color.rgb(28, 30, 36);
            p.text = Color.WHITE;
            p.secondaryText = Color.rgb(142, 142, 147);
            p.outline = Color.rgb(83, 85, 96);
            p.error = Color.rgb(229, 57, 53);
            p.success = Color.rgb(52, 199, 89);
            // DroidVM's original day/night semantic status-card colors.
            p.offlineCard = Color.rgb(58, 27, 27);
            p.onlineCard = Color.rgb(26, 56, 37);
        } else {
            p.background = Color.rgb(249, 248, 255);
            p.card = Color.rgb(239, 238, 245);
            p.raisedCard = Color.rgb(230, 229, 238);
            p.text = Color.rgb(29, 29, 34);
            p.secondaryText = Color.rgb(87, 86, 96);
            p.outline = Color.rgb(197, 196, 205);
            p.error = Color.rgb(179, 38, 30);
            p.success = Color.rgb(34, 132, 69);
            p.offlineCard = Color.rgb(250, 223, 224);
            p.onlineCard = Color.rgb(223, 250, 228);
        }

        p.primary = getAccent(context, accent, p.dark, dynamic);
        // Keep labels legible for pale accent selections as well as dark ones.
        double luminance = (0.2126 * Color.red(p.primary) + 0.7152 * Color.green(p.primary) + 0.0722 * Color.blue(p.primary)) / 255.0;
        p.onPrimary = luminance > 0.62 ? Color.rgb(20, 22, 27) : Color.WHITE;
        p.tonalButton = blend(p.primary, p.card, p.dark ? 0.24f : 0.13f);
        return p;
    }

    /** HTML-style radial background, centered in the upper-right corner. */
    public static android.graphics.drawable.Drawable createScreenBackground(Context context, Palette palette) {
        if (!palette.dark || palette.amoled) return new ColorDrawable(palette.background);
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float radius = (float)Math.sqrt((double)dm.widthPixels * dm.widthPixels + (double)dm.heightPixels * dm.heightPixels);
        GradientDrawable gradient = new GradientDrawable();
        gradient.setShape(GradientDrawable.RECTANGLE);
        gradient.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        gradient.setGradientCenter(0.98f, 0.02f);
        gradient.setGradientRadius(Math.max(radius, dm.widthPixels * 1.25f));
        gradient.setColors(new int[]{Color.rgb(26, 31, 46), palette.background});
        return gradient;
    }

    /** Keeps the status/navigation insets on the same palette as the app surface. */
    public static void applySystemBars(Activity activity, Palette palette) {
        Window window = activity.getWindow();
        if (Build.VERSION.SDK_INT >= 21) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            window.setBackgroundDrawable(createScreenBackground(activity, palette));
            window.setStatusBarColor(palette.background);
            window.setNavigationBarColor(palette.dark ? Color.BLACK : palette.background);
            if (Build.VERSION.SDK_INT >= 29) {
                window.setStatusBarContrastEnforced(false);
                window.setNavigationBarContrastEnforced(false);
            }
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        flags &= ~(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 23) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (!palette.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            if (!palette.dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    public static boolean isDark(Context context, String mode) {
        if ("DARK".equals(mode)) return true;
        if ("LIGHT".equals(mode)) return false;
        if (Build.VERSION.SDK_INT >= 29) {
            int mask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return mask == Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }

    public static int getAccent(Context context, String accentKey, boolean dark, boolean dynamic) {
        if (dynamic && Build.VERSION.SDK_INT >= 31) {
            String name = dark ? "system_accent1_200" : "system_accent1_600";
            int resourceId = context.getResources().getIdentifier(name, "color", "android");
            if (resourceId == 0) {
                resourceId = context.getResources().getIdentifier("system_accent1_500", "color", "android");
            }
            if (resourceId != 0) {
                try {
                    if (Build.VERSION.SDK_INT >= 23) return context.getResources().getColor(resourceId, context.getTheme());
                    return context.getResources().getColor(resourceId);
                } catch (Exception ignored) { }
            }
        }
        int index = 1;
        for (int i = 0; i < ACCENT_KEYS.length; i++) {
            if (ACCENT_KEYS[i].equals(accentKey)) {
                index = i;
                break;
            }
        }
        if ("GOLD".equals(accentKey)) return Color.rgb(229, 193, 88);
        float[] hsv = new float[3];
        hsv[0] = ACCENT_HUES[index];
        hsv[1] = dark ? 0.38f : 0.53f;
        hsv[2] = dark ? 0.86f : 0.58f;
        return Color.HSVToColor(hsv);
    }

    public static int blend(int foreground, int background, float amount) {
        float inverse = 1f - amount;
        int red = Math.round(Color.red(foreground) * amount + Color.red(background) * inverse);
        int green = Math.round(Color.green(foreground) * amount + Color.green(background) * inverse);
        int blue = Math.round(Color.blue(foreground) * amount + Color.blue(background) * inverse);
        return Color.rgb(red, green, blue);
    }
}
