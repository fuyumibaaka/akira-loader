package com.akira.loader;

import android.content.Context;

/** Simple Indonesian / English language helper persisted in SharedPreferences. */
public final class Lang {
    public static final String ID = "id";
    public static final String EN = "en";
    private static final String PREFS = "akira_access";
    private static final String KEY_LANG = "app_lang";

    private Lang() {}

    public static String get(Context context) {
        if (context == null) return ID;
        String code = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, ID);
        return EN.equals(code) ? EN : ID;
    }

    public static boolean isEn(Context context) {
        return EN.equals(get(context));
    }

    public static void set(Context context, String code) {
        if (context == null) return;
        String normalized = EN.equals(code) ? EN : ID;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANG, normalized).apply();
    }

    public static String t(Context context, String idText, String enText) {
        return isEn(context) ? enText : idText;
    }
}
