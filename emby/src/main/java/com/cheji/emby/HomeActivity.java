package com.cheji.emby;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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

/** 首页海报墙：按媒体库分区，每区一排海报 + 查看全部 */
public class HomeActivity extends Activity {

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF181022);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));

        tvServer = new TextView(this);
        tvServer.setTextSize(16f);
        tvServer.setTextColor(0xFFFFFFFF);
        tvServer.setBackgroundResource(R.drawable.chip_bg);
        tvServer.setPadding(dp(this, 14), dp(this, 6), dp(this, 14), dp(this, 6));
        tvServer.setText("…");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(this, 8);
        header.addView(tvServer, lp);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView btnRefresh = new TextView(this);
        btnRefresh.setText("刷新");
        btnRefresh.setTextSize(15f);
        btnRefresh.setTextColor(0xFFFFFFFF);
        btnRefresh.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
        header.addView(btnRefresh);

        TextView btnSwap = new TextView(this);
        btnSwap.setText("切换");
        btnSwap.setTextSize(15f);
        btnSwap.setTextColor(0xFFFFFFFF);
        btnSwap.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
        header.addView(btnSwap);

        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        sections = new LinearLayout(this);
        sections.setOrientation(LinearLayout.VERTICAL);
        sections.setPadding(dp(this, 12), dp(this, 4), dp(this, 12), dp(this, 24));
        scroll.addView(sections);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(); }
        });
        btnSwap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, MainActivity.class));
                finish();
            }
        });
        tvServer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, MainActivity.class));
                finish();
            }
        });
        load();
    }

    void load() {
        JSONObject s = Cfg.active(this);
        tvServer.setText(s != null ? s.optString("name") : "未选择服务器");
        sections.removeAllViews();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Section> out = new ArrayList<Section>();
                String err = null;
                try {
                    tok = Cfg.ensureToken(HomeActivity.this);
                    uid = Cfg.userId(HomeActivity.this);
                    String body = Cfg.get(HomeActivity.this, "/Users/" + uid + "/Views");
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
                                String ib = Cfg.get(HomeActivity.this, q);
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
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (ferr != null) {
                            Toast.makeText(HomeActivity.this, ferr, Toast.LENGTH_LONG).show();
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

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(0, dp(this, 14), 0, dp(this, 8));
            TextView tvName = new TextView(this);
            tvName.setText(name);
            tvName.setTextSize(19f);
            tvName.setTextColor(0xFFFFFFFF);
            tvName.setSingleLine(true);
            tvName.setEllipsize(TextUtils.TruncateAt.END);
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvAll = new TextView(this);
            tvAll.setText("查看全部 ›");
            tvAll.setTextSize(14f);
            tvAll.setTextColor(0xFFB9A8D6);
            tvAll.setPadding(dp(this, 12), dp(this, 4), 0, dp(this, 4));
            tvAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    Intent it = new Intent(HomeActivity.this, ListActivity.class);
                    it.putExtra("mode", "lib");
                    it.putExtra("parentId", v.optString("Id"));
                    it.putExtra("title", v.optString("Name"));
                    it.putExtra("collType", ct);
                    startActivity(it);
                }
            });
            head.addView(tvName);
            head.addView(tvAll);
            sections.addView(head);

            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            hs.addView(row);

            final int pw = dp(this, 108), ph = dp(this, 152);
            for (int k = 0; k < sec.items.size(); k++) {
                final JSONObject it = sec.items.get(k);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(pw, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = dp(this, 10);
                card.setLayoutParams(clp);

                android.widget.FrameLayout fl = new android.widget.FrameLayout(this);
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundResource(R.drawable.poster_bg);
                fl.addView(iv, new android.widget.FrameLayout.LayoutParams(pw, ph));
                double rating = it.optDouble("CommunityRating", 0);
                if (rating > 0) {
                    TextView rv = new TextView(this);
                    rv.setText(String.format("%.1f", rating));
                    rv.setTextSize(12f);
                    rv.setTextColor(Color.WHITE);
                    rv.setBackgroundResource(R.drawable.rating_bg);
                    rv.setPadding(dp(this, 5), dp(this, 1), dp(this, 5), dp(this, 1));
                    android.widget.FrameLayout.LayoutParams rlp = new android.widget.FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM | Gravity.RIGHT);
                    rlp.setMargins(0, 0, dp(this, 4), dp(this, 4));
                    fl.addView(rv, rlp);
                }
                if (!tok.isEmpty()) {
                    String img = Cfg.server(this) + "/Items/" + it.optString("Id")
                            + "/Images/Primary?maxHeight=260&quality=85&api_key=" + tok;
                    Img.load(img, iv);
                }
                card.addView(fl);

                TextView tt = new TextView(this);
                tt.setText(it.optString("Name"));
                tt.setTextSize(13f);
                tt.setTextColor(0xFFFFFFFF);
                tt.setSingleLine(true);
                tt.setEllipsize(TextUtils.TruncateAt.END);
                tt.setPadding(0, dp(this, 5), 0, 0);
                card.addView(tt);

                int year = it.optInt("ProductionYear", 0);
                TextView yt = new TextView(this);
                yt.setText(year > 0 ? String.valueOf(year) : "");
                yt.setTextSize(12f);
                yt.setTextColor(0xFFA99BBF);
                card.addView(yt);

                card.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        String type = it.optString("Type");
                        if ("Series".equals(type)) {
                            Intent it2 = new Intent(HomeActivity.this, ListActivity.class);
                            it2.putExtra("mode", "series");
                            it2.putExtra("parentId", it.optString("Id"));
                            it2.putExtra("title", it.optString("Name"));
                            startActivity(it2);
                        } else {
                            Intent it2 = new Intent(HomeActivity.this, PlayerActivity.class);
                            it2.putExtra("id", it.optString("Id"));
                            it2.putExtra("title", it.optString("Name"));
                            startActivity(it2);
                        }
                    }
                });
                row.addView(card);
            }
            sections.addView(hs);
        }
    }
}
