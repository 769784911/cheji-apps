package com.cheji.emby;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 媒体库/剧集的条目列表，带封面图 */
public class ListActivity extends Activity {

    ListView listView;
    List<JSONObject> items = new ArrayList<JSONObject>();
    ItemAdapter adapter;
    String mode, parentId, title, collType;
    String baseKeyQuery;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "lib";
        parentId = getIntent().getStringExtra("parentId");
        title = getIntent().getStringExtra("title");
        collType = getIntent().getStringExtra("collType");
        if (title != null) setTitle(title);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        listView = new ListView(this);
        listView.setDivider(null);
        root.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        adapter = new ItemAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                JSONObject o = items.get(position);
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
        });
        load();
    }

    void load() {
        final String server = Cfg.server(this);
        final String key = Cfg.key(this);
        baseKeyQuery = "&api_key=" + key;
        String include;
        String sort;
        String extraFields;
        if ("series".equals(mode)) {
            include = "Episode";
            sort = "ParentIndexNumber,IndexNumber";
            extraFields = ",ParentIndexNumber,IndexNumber";
        } else if ("movies".equals(collType)) {
            include = "Movie";
            sort = "SortName";
            extraFields = ",ProductionYear";
        } else if ("tvshows".equals(collType)) {
            include = "Series";
            sort = "SortName";
            extraFields = ",ProductionYear";
        } else {
            include = "Movie,Series";
            sort = "SortName";
            extraFields = ",ProductionYear";
        }
        final String url = server + "/Items?ParentId=" + parentId
                + "&Recursive=true&IncludeItemTypes=" + include
                + "&SortBy=" + sort + "&Limit=500&Fields=RunTimeTicks" + extraFields
                + baseKeyQuery;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<JSONObject> out = new ArrayList<JSONObject>();
                String err = null;
                try {
                    String body = Net.get(url);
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

    class ItemAdapter extends BaseAdapter {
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
                row.setPadding(16, 8, 16, 8);
                ImageView iv = new ImageView(ListActivity.this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(88, 124));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setTag("cover");
                LinearLayout col = new LinearLayout(ListActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(16, 0, 0, 0);
                TextView t1 = new TextView(ListActivity.this);
                t1.setTag("t1");
                t1.setTextSize(17f);
                t1.setMaxLines(2);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                TextView t2 = new TextView(ListActivity.this);
                t2.setTag("t2");
                t2.setTextSize(13f);
                t2.setTextColor(0xFFAAAAAA);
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
            String img = Cfg.server(ListActivity.this) + "/Items/" + o.optString("Id")
                    + "/Images/Primary?maxHeight=240&api_key=" + Cfg.key(ListActivity.this);
            ImgLoader.load(img, cover);
            return row;
        }
    }

    static class ImgLoader {
        static HashMap<String, Bitmap> cache = new HashMap<String, Bitmap>();
        static HashMap<ImageView, String> pending = new HashMap<ImageView, String>();
        static ExecutorService pool = Executors.newFixedThreadPool(2);

        static void load(final String url, final ImageView iv) {
            Bitmap b = cache.get(url);
            if (b != null) { iv.setImageBitmap(b); return; }
            synchronized (pending) { pending.put(iv, url); }
            iv.setImageDrawable(null);
            pool.submit(new Runnable() {
                @Override public void run() {
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                        c.setConnectTimeout(8000);
                        c.setReadTimeout(15000);
                        InputStream in = c.getInputStream();
                        final Bitmap bm = BitmapFactory.decodeStream(in);
                        in.close();
                        c.disconnect();
                        if (bm != null) {
                            if (cache.size() > 200) cache.clear();
                            cache.put(url, bm);
                            iv.post(new Runnable() {
                                @Override public void run() {
                                    String want;
                                    synchronized (pending) { want = pending.get(iv); }
                                    if (url.equals(want)) iv.setImageBitmap(bm);
                                }
                            });
                        }
                    } catch (Exception ignored) { }
                }
            });
        }
    }
}
