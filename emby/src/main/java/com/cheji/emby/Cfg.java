package com.cheji.emby;

import android.content.Context;
import android.content.SharedPreferences;

final class Cfg {
    static final String DEF_SERVER = "http://192.168.9.2:8096";
    static final String DEF_KEY = "efd6ccb161db4f18b468754df8baf55d";

    static String server(Context c) {
        SharedPreferences sp = c.getSharedPreferences("cheji_emby", Context.MODE_PRIVATE);
        String s = sp.getString("server", DEF_SERVER);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    static String key(Context c) {
        SharedPreferences sp = c.getSharedPreferences("cheji_emby", Context.MODE_PRIVATE);
        return sp.getString("key", DEF_KEY);
    }
}
