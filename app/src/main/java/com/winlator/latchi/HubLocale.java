package com.winlator.latchi;

import android.content.Context;
import android.content.res.Configuration;
import androidx.preference.PreferenceManager;
import java.util.Locale;

public final class HubLocale {
    private HubLocale(){}
    public static boolean ar(Context c){return "ar".equals(PreferenceManager.getDefaultSharedPreferences(c).getString("hub_language","ar"));}
    public static String t(Context c,String arabic,String english){return ar(c)?arabic:english;}
    public static Context wrap(Context base){Configuration config=new Configuration(base.getResources().getConfiguration());Locale locale=new Locale(ar(base)?"ar":"en");config.setLocale(locale);config.setLayoutDirection(locale);return base.createConfigurationContext(config);}
    public static void toggle(Context c){PreferenceManager.getDefaultSharedPreferences(c).edit().putString("hub_language",ar(c)?"en":"ar").apply();}
}
