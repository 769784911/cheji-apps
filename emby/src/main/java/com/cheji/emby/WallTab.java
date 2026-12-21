package com.cheji.emby;

import android.app.Activity;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 媒体库 Tab：按库分区，一排海报 + 查看全部 */
class WallTab {

    final Activity act;
    final LinearLayout root;
    LinearLayout sections;
    TextView tvServer;
    String tok = "", uid = "";

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    static class Section {
        JSONObject view;
        List<JSONObject> items = new ArrayList<JSONObject>();
    }

    WallTab(Activity a) {
        act = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
    }

    View build() {
        LinearLayout header = new LinearLayout(act);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));

        tvServer = new TextView(act);
        tvServer.setTextSize(16f);
        tvServer.setTextColor(0xFFFFFFFF);
        tvServer.setBackgroundResource(R.drawable.chip_bg);
        tvServer.setPadding(dp(act, 14), dp(act, 6), dp(act, 14), dp(act, 6));
        tvServer.setText("…");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(act, 8);
        header.addView(tvServer, lp);
        tvServer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (act instanceof MainActivity) ((MainActivity) act).switchTab(2);
            }
        });

        View spacer = new View(act);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView btnSearch = new TextView(act);
        btnSearch.setText("搜索");
        btnSearch.setTextSize(15f);
        btnSearch.setTextColor(0xFFFFFFFF);
        btnSearch.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (act instanceof MainActivity) ((MainActivity) act).switchTab(1);
            }
        });
        header.addView(btnSearch);

        TextView btnRefresh = new TextView(act);
        btnRefresh.setText("刷新");
        btnRefresh.setTextSize(15f);
        btnRefresh.setTextColor(0xFFFFFFFF);
        btnRefresh.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(); }
        });
        header.addView(btnRefresh);
        root.addView(header);

        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        sections = new LinearLayout(act);
        sections.setOrientation(LinearLayout.VERTICAL);
        sections.setPadding(dp(act, 12), dp(act, 4), dp(act, 12), dp(act, 24));
        scroll.addView(sections);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (Cfg.servers(act).length() == 0) {
            TextView hint = new TextView(act);
            hint.setText("还没有影视服务器，去「服务器」里添加一个 Emby 账号");
            hint.setTextColor(0xFFB9A8D6);
            hint.setTextSize(15f);
            hint.setPadding(dp(act, 12), dp(act, 24), dp(act, 12), 0);
            sections.addView(hint);
            return root;
        }
        load();
        return root;
    }

    void load() {
        JSONObject s = Cfg.active(act);
        tvServer.setText(s != null ? s.optString("name") : "未选择服务器");
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Section> out = new ArrayList<Section>();
                String err = null;
                try {
                    tok = Cfg.ensureToken(act);
                    uid = Cfg.userId(act);
                    String body = Cfg.get(act, "/Users/" + uid + "/Views");
                    JSONArray views = new JSONObject(body).optJSONArray("Items");
                    if (views != null) {
                        for (int i = 0; i < views.length(); i++) {
                            JSONObject v = views.getJSONObject(i);
                            String ct = v.optString("CollectionType");
                            if ("music".equals(ct) || "books".equals(ct) || "playlists".equals(ct)
                                    || "boxsets".equals(ct) || "musicvideos".equals(ct)) continue;
                            String include;
                            if ("movies".equals(ct)) include = "Movie";
                            else if ("tvshows".equals(ct)) include = "Series";
                            else include = "Movie,Series";
                            Section sec = new Section();
                            sec.view = v;
                            try {
                                String q = "/Users/" + uid + "/Items?ParentId=" + v.optString("Id")
                                        + "&Recursive=true&IncludeItemTypes=" + include
                                        + "&SortBy=DateCreated&SortOrder=Descending"
                                        + "&Limit=12&Fields=ProductionYear,CommunityRating";
                                String ib = Cfg.get(act, q);
                                JSONArray arr = new JSONObject(ib).optJSONArray("Items");
                                if (arr != null) for (int k = 0; k < arr.length(); k++) sec.items.add(arr.getJSONObject(k));
                            } catch (Exception ignored) { }
                            if (!sec.items.isEmpty()) out.add(sec);
                        }
                    }
                } catch (Exception e) {
                    err = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String ferr = err;
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (ferr != null) {
                            Toast.makeText(act, ferr, Toast.LENGTH_LONG).show();
                            return;
                        }
                        render(out);
                    }
                });
            }
        }).start();
    }

    void render(List<Section> secs) {
        sections.removeAllViews();
        for (final Section sec : secs) {
            final JSONObject v = sec.view;
            String name = v.optString("Name");
            final String ct = v.optString("CollectionType");

            LinearLayout head = new LinearLayout(act);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(0, dp(act, 14), 0, dp(act, 8));
            TextView tvName = new TextView(act);
            tvName.setText(name);
            tvName.setTextSize(19f);
            tvName.setTextColor(0xFFFFFFFF);
            tvName.setSingleLine(true);
            tvName.setEllipsize(TextUtils.TruncateAt.END);
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvAll = new TextView(act);
            tvAll.setText("查看全部 ›");
            tvAll.setTextSize(14f);
            tvAll.setTextColor(0xFFB9A8D6);
            tvAll.setPadding(dp(act, 12), dp(act, 4), 0, dp(act, 4));
            tvAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    android.content.Intent it = new android.content.Intent(act, ListActivity.class);
                    it.putExtra("mode", "lib");
                    it.putExtra("parentId", v.optString("Id"));
                    it.putExtra("title", v.optString("Name"));
                    it.putExtra("collType", ct);
                    act.startActivity(it);
                }
            });
            head.addView(tvName);
            head.addView(tvAll);
            sections.addView(head);

            HorizontalScrollView hs = new HorizontalScrollView(act);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            hs.addView(row);

            final int pw = dp(act, 108), ph = dp(act, 152);
            for (int k = 0; k < sec.items.size(); k++) {
                final JSONObject it = sec.items.get(k);
                LinearLayout card = new LinearLayout(act);
                card.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(pw, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = dp(act, 10);
                card.setLayoutParams(clp);

                FrameLayout fl = new FrameLayout(act);
                ImageView iv = new ImageView(act);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundResource(R.drawable.poster_bg);
                fl.addView(iv, new FrameLayout.LayoutParams(pw, ph));
                double rating = it.optDouble("CommunityRating", 0);
                if (rating > 0) {
                    TextView rv = new TextView(act);
                    rv.setText(String.format("%.1f", rating));
                    rv.setTextSize(12f);
                    rv.setTextColor(Color.WHITE);
                    rv.setBackgroundResource(R.drawable.rating_bg);
                    rv.setPadding(dp(act, 5), dp(act, 1), dp(act, 5), dp(act, 1));
                    FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM | Gravity.RIGHT);
                    rlp.setMargins(0, 0, dp(act, 4), dp(act, 4));
                    fl.addView(rv, rlp);
                }
                if (!tok.isEmpty()) {
                    String img = Cfg.server(act) + "/Items/" + it.optString("Id")
                            + "/Images/Primary?maxHeight=260&quality=85&api_key=" + tok;
                    Img.load(img, iv);
                }
                card.addView(fl);

                TextView tt = new TextView(act);
                tt.setText(it.optString("Name"));
                tt.setTextSize(13f);
                tt.setTextColor(0xFFFFFFFF);
                tt.setSingleLine(true);
                tt.setEllipsize(TextUtils.TruncateAt.END);
                tt.setPadding(0, dp(act, 5), 0, 0);
                card.addView(tt);

                int year = it.optInt("ProductionYear", 0);
                TextView yt = new TextView(act);
                yt.setText(year > 0 ? String.valueOf(year) : "");
                yt.setTextSize(12f);
                yt.setTextColor(0xFFA99BBF);
                card.addView(yt);

                card.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        String type = it.optString("Type");
                        if ("Series".equals(type)) {
                            android.content.Intent it2 = new android.content.Intent(act, ListActivity.class);
                            it2.putExtra("mode", "series");
                            it2.putExtra("parentId", it.optString("Id"));
                            it2.putExtra("title", it.optString("Name"));
                            act.startActivity(it2);
                        } else {
                            android.content.Intent it2 = new android.content.Intent(act, PlayerActivity.class);
                            it2.putExtra("id", it.optString("Id"));
                            it2.putExtra("title", it.optString("Name"));
                            act.startActivity(it2);
                        }
                    }
                });
                row.addView(card);
            }
            sections.addView(hs);
        }
    }
}
