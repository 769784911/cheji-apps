package com.cheji.emby;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;

/** 多服务器配置 + Emby 账号密码登录 */
final class Cfg {
    static final String DEF_SERVER = "http://192.168.9.2:8096";
    static final String AUTH_HDR =
            "MediaBrowser Client=\"cheji\", Device=\"car\", DeviceId=\"cheji-emby\", Version=\"1.0.0\"";

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("cheji_emby", Context.MODE_PRIVATE);
    }

    /** 地址清洗：去空格/全角符号，缺 http:// 补上，缺端口补 8096 */
    static String normalize(String raw) {
        String s = raw == null ? "" : raw.trim();
        s = s.replace("\uff1a", ":").replace("\uff0e", ".").replace("\uff0f", "/").replace(" ", "");
        if (s.isEmpty()) s = DEF_SERVER;
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(":")) s = s.substring(0, s.length() - 1);
        try {
            URL u = new URL(s);
            if (u.getPort() == -1) {
                String path = u.getPath() == null ? "" : u.getPath();
                if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
                s = u.getProtocol() + "://" + u.getHost() + ":8096" + path;
            }
        } catch (Exception ignored) { }
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ================= 多服务器存储 =================

    static JSONArray servers(Context c) {
        try {
            return new JSONArray(sp(c).getString("servers", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static void saveServers(Context c, JSONArray arr) {
        sp(c).edit().putString("servers", arr.toString()).apply();
    }

    static String activeId(Context c) {
        return sp(c).getString("active_id", "");
    }

    static JSONObject active(Context c) {
        JSONArray a = servers(c);
        String id = activeId(c);
        JSONObject first = null;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            if (first == null) first = o;
            if (o.optString("id").equals(id)) return o;
        }
        return first;
    }

    static void setActive(Context c, String id) {
        sp(c).edit().putString("active_id", id).apply();
    }

    static JSONObject findById(Context c, String id) {
        JSONArray a = servers(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optString("id").equals(id)) return o;
        }
        return null;
    }

    static void upsert(Context c, JSONObject srv) {
        try {
            JSONArray a = servers(c);
            boolean found = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && o.optString("id").equals(srv.optString("id"))) {
                    a.put(i, srv);
                    found = true;
                    break;
                }
            }
            if (!found) a.put(srv);
            saveServers(c, a);
        } catch (Exception ignored) { }
    }

    static void removeServer(Context c, String id) {
        try {
            JSONArray a = servers(c), b = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && !o.optString("id").equals(id)) b.put(o);
            }
            saveServers(c, b);
        } catch (Exception ignored) { }
    }

    static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** 老版本(单服务器 key=server/user/pass/token/userId) 自动迁移成多服务器列表 */
    static void migrate(Context c) {
        if (servers(c).length() > 0) return;
        SharedPreferences p = sp(c);
        String u = p.getString("user", "");
        if (u.isEmpty()) return;
        try {
            JSONObject s = new JSONObject();
            s.put("id", newId());
            String url = normalize(p.getString("server", DEF_SERVER));
            s.put("name", url.replace("http://", "").replace("https://", ""));
            s.put("url", url);
            s.put("user", u);
            s.put("pass", p.getString("pass", ""));
            s.put("token", p.getString("token", ""));
            s.put("userId", p.getString("userId", ""));
            upsert(c, s);
            setActive(c, s.optString("id"));
        } catch (Exception ignored) { }
    }

    // ================= 当前激活服务器的访问器 =================

    static String server(Context c) {
        JSONObject s = active(c);
        return normalize(s != null ? s.optString("url") : DEF_SERVER);
    }

    static String user(Context c) {
        JSONObject s = active(c);
        return s == null ? "" : s.optString("user");
    }

    static String pass(Context c) {
        JSONObject s = active(c);
        return s == null ? "" : s.optString("pass");
    }

    static String token(Context c) {
        JSONObject s = active(c);
        return s == null ? "" : s.optString("token");
    }

    static String userId(Context c) {
        JSONObject s = active(c);
        return s == null ? "" : s.optString("userId");
    }

    // ================= 登录 =================

    /** 账号密码登录，成功把 token/userId 写回 srv 并保存 */
    static String login(Context c, JSONObject srv) throws Exception {
        String srvUrl = normalize(srv.optString("url"));
        String u = srv.optString("user"), p = srv.optString("pass");
        if (u.isEmpty()) throw new Exception("请填用户名");
        String body = new JSONObject().put("Username", u).put("Pw", p).toString();
        HttpURLConnection conn;
        int code;
        try {
            conn = (HttpURLConnection) new URL(srvUrl + "/Users/AuthenticateByName").openConnection();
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
            throw new Exception("连不上 " + srvUrl + "（检查地址、端口和WiFi）");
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
        srv.put("url", srvUrl);
        srv.put("token", tok);
        srv.put("userId", uid);
        upsert(c, srv);
        return tok;
    }

    static String ensureToken(Context c) throws Exception {
        JSONObject s = active(c);
        if (s == null) throw new Exception("还没有添加影视服务器");
        String t = s.optString("token");
        if (!t.isEmpty() && !s.optString("userId").isEmpty()) return t;
        return login(c, s);
    }

    /** 统计电影/剧集数量（直接对指定服务器，不依赖激活状态） */
    static void fetchStats(Context c, JSONObject srv) {
        try {
            String base = normalize(srv.optString("url"));
            String tok = srv.optString("token");
            String uid = srv.optString("userId");
            if (tok.isEmpty() || uid.isEmpty()) return;
            String m = Net.get(base + "/Users/" + uid + "/Items?Recursive=true&IncludeItemTypes=Movie&Limit=1&api_key=" + tok);
            srv.put("movies", new JSONObject(m).optInt("TotalRecordCount", 0));
            String s = Net.get(base + "/Users/" + uid + "/Items?Recursive=true&IncludeItemTypes=Series&Limit=1&api_key=" + tok);
            srv.put("series", new JSONObject(s).optInt("TotalRecordCount", 0));
            srv.put("ts", System.currentTimeMillis());
            upsert(c, srv);
        } catch (Exception ignored) { }
    }

    /** 带 token 的 GET；401 时用账号密码重登一次 */
    static String get(Context c, String pathWithQuery) throws Exception {
        JSONObject s = active(c);
        if (s == null) throw new Exception("还没有添加影视服务器");
        String tok = ensureToken(c);
        String base = normalize(s.optString("url"));
        String sep = pathWithQuery.contains("?") ? "&" : "?";
        try {
            return Net.get(base + pathWithQuery + sep + "api_key=" + tok);
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            if (m.contains("401") || m.contains("403")) {
                JSONObject s2 = findById(c, s.optString("id"));
                if (s2 == null) s2 = s;
                s2.put("token", "");
                upsert(c, s2);
                tok = login(c, s2);
                return Net.get(base + pathWithQuery + sep + "api_key=" + tok);
            }
            if (e instanceof java.io.IOException) {
                throw new Exception("连不上 " + base + "（检查地址、端口和WiFi）");
            }
            throw e;
        }
    }
}
