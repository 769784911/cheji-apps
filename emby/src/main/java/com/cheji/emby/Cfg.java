package com.cheji.emby;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 配置 + 账号密码登录 Emby（拿 AccessToken） */
final class Cfg {
    static final String DEF_SERVER = "http://192.168.9.2:8096";
    static final String AUTH_HDR =
            "MediaBrowser Client=\"cheji\", Device=\"car\", DeviceId=\"cheji-emby\", Version=\"1.0.0\"";

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("cheji_emby", Context.MODE_PRIVATE);
    }

    /** 地址清洗：去空格/全角符号，缺 http:// 补上，缺端口补 8096，去掉末尾斜杠 */
    static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        s = s.replace("\uff1a", ":").replace("\uff0e", ".").replace("\uff0f", "/").replace(" ", "");
        if (s.isEmpty()) s = DEF_SERVER;
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(":")) s = s.substring(0, s.length() - 1);
        try {
            java.net.URL u = new java.net.URL(s);
            if (u.getPort() == -1) {
                String path = u.getPath() == null ? "" : u.getPath();
                if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
                s = u.getProtocol() + "://" + u.getHost() + ":8096" + path;
            }
        } catch (Exception ignored) { }
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    static String server(Context c) {
        return normalize(sp(c).getString("server", DEF_SERVER));
    }

    static String user(Context c) { return sp(c).getString("user", ""); }
    static String pass(Context c) { return sp(c).getString("pass", ""); }
    static String token(Context c) { return sp(c).getString("token", ""); }
    static String userId(Context c) { return sp(c).getString("userId", ""); }
    static String key(Context c) { return token(c); } // 兼容旧调用

    static void clearToken(Context c) {
        sp(c).edit().remove("token").remove("userId").apply();
    }

    /** 账号密码登录，成功保存 token/userId */
    static String login(Context c) throws Exception {
        String srv = server(c);
        String u = user(c), p = pass(c);
        if (u.isEmpty()) throw new Exception("请先在设置里填写账号密码");
        String body = new JSONObject().put("Username", u).put("Pw", p).toString();
        HttpURLConnection conn;
        int code;
        try {
            conn = (HttpURLConnection) new URL(srv + "/Users/AuthenticateByName").openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("X-Emby-Authorization", AUTH_HDR);
            OutputStream os = conn.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
            code = conn.getResponseCode();
        } catch (java.io.IOException e) {
            throw new Exception("连不上 " + srv + "（检查地址、端口和WiFi）");
        }
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
        }
        conn.disconnect();
        String resp = new String(bo.toByteArray(), "UTF-8");
        if (code == 401) throw new Exception("账号或密码错误");
        if (code >= 400) throw new Exception("登录失败 HTTP " + code);
        JSONObject o = new JSONObject(resp);
        String tok = o.optString("AccessToken");
        String uid = "";
        JSONObject uo = o.optJSONObject("User");
        if (uo != null) uid = uo.optString("Id");
        if (tok.isEmpty()) throw new Exception("登录响应没有 token");
        sp(c).edit().putString("token", tok).putString("userId", uid).apply();
        return tok;
    }

    static String ensureToken(Context c) throws Exception {
        String t = token(c);
        if (!t.isEmpty() && !userId(c).isEmpty()) return t;
        return login(c);
    }

    /** 带 token 的 GET；401 时自动重登一次 */
    static String get(Context c, String pathWithQuery) throws Exception {
        String tok = ensureToken(c);
        String sep = pathWithQuery.contains("?") ? "&" : "?";
        try {
            return Net.get(server(c) + pathWithQuery + sep + "api_key=" + tok);
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            if (m.contains("401") || m.contains("403")) {
                clearToken(c);
                tok = ensureToken(c);
                return Net.get(server(c) + pathWithQuery + sep + "api_key=" + tok);
            }
            if (e instanceof java.io.IOException) {
                throw new Exception("连不上 " + server(c) + "（检查地址、端口和WiFi）");
            }
            throw e;
        }
    }
}
