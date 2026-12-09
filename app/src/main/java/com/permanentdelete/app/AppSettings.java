package com.permanentdelete.app;

import android.content.Context;
import android.content.SharedPreferences;

final class AppSettings {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean spanish(Context c) { return "es".equals(prefs(c).getString("language","en")); }
    static String tr(Context c,String en,String es) { return spanish(c)?es:en; }
    static boolean gentle(Context c) { return prefs(c).getBoolean("gentle",false); }
    static String theme(Context c) { return prefs(c).getString("theme","dark"); }
    static boolean large(Context c) { return prefs(c).getBoolean("large",false); }
    static boolean contrast(Context c) { return prefs(c).getBoolean("contrast",false); }
}
