package com.cheji.emby;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 媒体库海报墙(网格) / 剧集分集列表 */
public class ListActivity extends Activity {

    String mode, parentId, title, collType, query;
    String tok = "";
    List<JSONObject> items = new ArrayList<JSONObject>();
    BaseAdapter adapter;
    GridView grid;
    ListView list;

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "lib";
        parentId = getIntent().getStringExtra("parentId");
        title = getIntent().getStringExtra("title");
        collType = getIntent().getStringExtra("collType");
        query = getIntent().getStringExtra("query");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF181022);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(this, 8), dp(this, 8), dp(this, 12), dp(this, 8));
        TextView btnBack = new TextView(this);
        btnBack.setText("‹ 返回");
        btnBack.setTextSize(16f);
        btnBack.setTextColor(0xFFFFFFFF);
        btnBack.setPadding(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title != null ? title : "");
        tvTitle.setTextSize(19f);
        tvTitle.setTextColor(0xFFFFFFFF);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        tvTitle.setPadding(dp(this, 8), 0, 0, 0);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(btnBack);
        header.addView(tvTitle);
        root.addView(header);

        if ("series".equals(mode)) {
            list = new ListView(this);
            list.setDivider(null);
            list.setSelector(android.R.color.transparent);
            root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            adapter = new EpisodeAdapter();
            list.setAdapter(adapter);
            list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    openItem(items.get(position));
                }
            });
        } else {
            float d = getResources().getDisplayMetrics().density;
            int cols = Math.max(3, (int) (getResources().getDisplayMetrics().widthPixels / (118 * d)));
            grid = new GridView(this);
            grid.setNumColumns(cols);
            grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setHorizontalSpacing(dp(this, 8));
            grid.setVerticalSpacing(dp(this, 12));
            grid.setPadding(dp(this, 8), dp(this, 8), dp(this, 8), dp(this, 16));
            grid.setClipToPadding(false);
            grid.setSelector(android.R.color.transparent);
            grid.setVerticalScrollBarEnabled(false);
            root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            adapter = new PosterAdapter();
            grid.setAdapter(adapter);
            grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    openItem(items.get(position));
                }
            });
        }
        setContentView(root);
        load();
    }

    void openItem(JSONObject o) {
        String type = o.optString("Type");
        String itemId = o.optString("Id");
        String name = o.optString("Name");
        if ("Series".equals(type)) {
            Intent it = new Intent(ListActivity.this, ListActivity.class);
            it.putExtra("mode", "series");
            it.putExtra("parentId", itemId);
            it.putExtra("title", name);
            startActivity(it);
        } else {
            Intent it = new Intent(ListActivity.this, PlayerActivity.class);
            it.putExtra("id", itemId);
            it.putExtra("title", name);
            startActivity(it);
        }
    }

    void load() {
        String include, sort, extraFields;
        if ("series".equals(mode)) {
            include = "Episode";
            sort = "ParentIndexNumber,IndexNumber";
            extraFields = ",ParentIndexNumber,IndexNumber";
        } else if ("movies".equals(collType)) {
            include = "Movie";
            sort = "SortName";
            extraFields = ",ProductionYear,CommunityRating";
        } else if ("tvshows".equals(collType)) {
            include = "Series";
            sort = "SortName";
            extraFields = ",ProductionYear,CommunityRating";
        } else {
            include = "Movie,Series";
            sort = "SortName";
            extraFields = ",ProductionYear,CommunityRating";
        }
        final String path;
        if ("search".equals(mode)) {
            String enc = "";
            try { enc = java.net.URLEncoder.encode(query == null ? "" : query, "UTF-8"); } catch (Exception ignored) { }
            path = "/Users/" + Cfg.userId(this) + "/Items?SearchTerm=" + enc
                    + "&Recursive=true&IncludeItemTypes=Movie,Series&Limit=100"
                    + "&Fields=ProductionYear,CommunityRating,RunTimeTicks";
        } else {
            path = "/Users/" + Cfg.userId(this) + "/Items?ParentId=" + parentId
                    + "&Recursive=true&IncludeItemTypes=" + include
                    + "&SortBy=" + sort + "&Limit=1000&Fields=RunTimeTicks" + extraFields;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final List<JSONObject> out = new ArrayList<JSONObject>();
                String err = null;
                try {
                    String body = Cfg.get(ListActivity.this, path);
                    tok = Cfg.token(ListActivity.this);
                    JSONArray arr = new JSONObject(body).optJSONArray("Items");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) out.add(arr.getJSONObject(i));
                } catch (Exception e) {
                    err = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String ferr = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        items.clear();
                        items.addAll(out);
                        adapter.notifyDataSetChanged();
                        if (ferr != null) Toast.makeText(ListActivity.this, "加载失败: " + ferr, Toast.LENGTH_LONG).show();
                        else if (out.isEmpty()) Toast.makeText(ListActivity.this, "这个库里没有内容", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    /** 海报网格 */
    class PosterAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View cv, ViewGroup parent) {
            JSONObject o = items.get(i);
            LinearLayout card;
            if (cv instanceof LinearLayout) {
                card = (LinearLayout) cv;
            } else {
                card = new LinearLayout(ListActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setLayoutParams(new AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                int ph = dp(ListActivity.this, 168);

                android.widget.FrameLayout fl = new android.widget.FrameLayout(ListActivity.this);
                ImageView iv = new ImageView(ListActivity.this);
                iv.setTag("cover");
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundResource(R.drawable.poster_bg);
                fl.addView(iv, new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ph));
                TextView rv = new TextView(ListActivity.this);
                rv.setTag("rating");
                rv.setTextSize(12f);
                rv.setTextColor(Color.WHITE);
                rv.setBackgroundResource(R.drawable.rating_bg);
                rv.setPadding(dp(ListActivity.this, 5), dp(ListActivity.this, 1), dp(ListActivity.this, 5), dp(ListActivity.this, 1));
                android.widget.FrameLayout.LayoutParams rlp = new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.RIGHT);
                rlp.setMargins(0, 0, dp(ListActivity.this, 4), dp(ListActivity.this, 4));
                fl.addView(rv, rlp);
                card.addView(fl);

                TextView t1 = new TextView(ListActivity.this);
                t1.setTag("t1");
                t1.setTextSize(14f);
                t1.setTextColor(0xFFFFFFFF);
                t1.setSingleLine(true);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                t1.setPadding(0, dp(ListActivity.this, 4), 0, 0);
                card.addView(t1);

                TextView t2 = new TextView(ListActivity.this);
                t2.setTag("t2");
                t2.setTextSize(12f);
                t2.setTextColor(0xFFA99BBF);
                card.addView(t2);
            }
            card.setBackgroundColor(0x00000000);
            ((TextView) card.findViewWithTag("t1")).setText(o.optString("Name"));
            int year = o.optInt("ProductionYear", 0);
            ((TextView) card.findViewWithTag("t2")).setText(year > 0 ? String.valueOf(year) : "");
            double rating = o.optDouble("CommunityRating", 0);
            TextView rv = (TextView) card.findViewWithTag("rating");
            if (rating > 0) {
                rv.setVisibility(View.VISIBLE);
                rv.setText(String.format("%.1f", rating));
            } else {
                rv.setVisibility(View.GONE);
            }
            ImageView cover = (ImageView) card.findViewWithTag("cover");
            if (!tok.isEmpty()) {
                String img = Cfg.server(ListActivity.this) + "/Items/" + o.optString("Id")
                        + "/Images/Primary?maxHeight=260&quality=85&api_key=" + tok;
                Img.load(img, cover);
            }
            return card;
        }
    }

    /** 分集列表 */
    class EpisodeAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row;
            if (cv instanceof LinearLayout) {
                row = (LinearLayout) cv;
            } else {
                row = new LinearLayout(ListActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(ListActivity.this, 12), dp(ListActivity.this, 8), dp(ListActivity.this, 12), dp(ListActivity.this, 8));
                ImageView iv = new ImageView(ListActivity.this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(dp(ListActivity.this, 96), dp(ListActivity.this, 56)));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundResource(R.drawable.poster_bg);
                iv.setTag("cover");
                LinearLayout col = new LinearLayout(ListActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(ListActivity.this, 14), 0, 0, 0);
                TextView t1 = new TextView(ListActivity.this);
                t1.setTag("t1");
                t1.setTextSize(16f);
                t1.setTextColor(0xFFFFFFFF);
                t1.setSingleLine(true);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                TextView t2 = new TextView(ListActivity.this);
                t2.setTag("t2");
                t2.setTextSize(12f);
                t2.setTextColor(0xFFA99BBF);
                col.addView(t1);
                col.addView(t2);
                row.addView(iv);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            JSONObject o = items.get(i);
            String name = o.optString("Name");
            String type = o.optString("Type");
            int year = o.optInt("ProductionYear", 0);
            String sub;
            if ("Episode".equals(type)) {
                int s = o.optInt("ParentIndexNumber", 0);
                int e = o.optInt("IndexNumber", 0);
                sub = "S" + (s < 10 ? "0" : "") + s + "E" + (e < 10 ? "0" : "") + e;
                long ticks = o.optLong("RunTimeTicks", 0);
                if (ticks > 0) sub += "  " + (ticks / 10000000L / 60) + " 分钟";
            } else if ("Series".equals(type)) {
                sub = ("剧集" + (year > 0 ? "  " + year : ""));
            } else {
                sub = (year > 0 ? String.valueOf(year) : "");
                long ticks = o.optLong("RunTimeTicks", 0);
                if (ticks > 0) sub += (sub.isEmpty() ? "" : "  ") + (ticks / 10000000L / 60) + " 分钟";
            }
            ((TextView) row.findViewWithTag("t1")).setText(name);
            ((TextView) row.findViewWithTag("t2")).setText(sub);
            ImageView cover = (ImageView) row.findViewWithTag("cover");
            if (!tok.isEmpty()) {
                String img = Cfg.server(ListActivity.this) + "/Items/" + o.optString("Id")
                        + "/Images/Primary?maxHeight=160&api_key=" + tok;
                Img.load(img, cover);
            }
            return row;
        }
    }
}
