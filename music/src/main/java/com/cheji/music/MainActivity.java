package com.cheji.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 车机音乐：两种来源
 *  - 飞牛音乐（默认，走 NAS 上的 music-proxy 58035，实时转 MP3，APE 也能放）
 *  - musicgo（go-music-dl 58033 的本地曲库）
 */
public class MainActivity extends Activity {

    static final String DEFAULT_FEINIU = "http://192.168.9.2:58035";
    static final String DEFAULT_MUSICGO = "http://192.168.9.2:58033";

    ListView listView;
    TextView tvNow, tvTime;
    SeekBar seekBar;
    TextView btnPlay;
    List<Track> tracks = new ArrayList<Track>();
    TrackAdapter adapter;
    MediaPlayer mp;
    int current = -1;
    int offsetSec = 0;          // 飞牛代理模式：本次流从第几秒开始
    SharedPreferences sp;
    Handler handler = new Handler();
    Runnable tick;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("cheji_music", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(16, 8, 16, 8);
        TextView title = new TextView(this);
        title.setText("车机音乐");
        title.setTextSize(20f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnRefresh = new TextView(this);
        btnRefresh.setText(" 刷新 ");
        btnRefresh.setTextSize(16f);
        btnRefresh.setPadding(16, 12, 16, 12);
        TextView btnCfg = new TextView(this);
        btnCfg.setText(" 设置 ");
        btnCfg.setTextSize(16f);
        btnCfg.setPadding(16, 12, 16, 12);
        header.addView(title);
        header.addView(btnRefresh);
        header.addView(btnCfg);
        root.addView(header);

        listView = new ListView(this);
        listView.setDivider(null);
        root.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(0xFF202020);
        bar.setPadding(8, 4, 8, 4);
        tvNow = new TextView(this);
        tvNow.setText("未播放");
        tvNow.setTextSize(14f);
        tvNow.setSingleLine(true);
        tvNow.setEllipsize(TextUtils.TruncateAt.END);
        tvNow.setPadding(8, 4, 8, 0);
        bar.addView(tvNow);

        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER_VERTICAL);
        TextView btnPrev = new TextView(this);
        btnPrev.setText(" 上一首 ");
        btnPrev.setTextSize(15f);
        btnPrev.setPadding(12, 14, 12, 14);
        btnPlay = new TextView(this);
        btnPlay.setText(" 播放 ");
        btnPlay.setTextSize(15f);
        btnPlay.setPadding(12, 14, 12, 14);
        TextView btnNext = new TextView(this);
        btnNext.setText(" 下一首 ");
        btnNext.setTextSize(15f);
        btnNext.setPadding(12, 14, 12, 14);
        seekBar = new SeekBar(this);
        seekBar.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvTime = new TextView(this);
        tvTime.setText("00:00");
        tvTime.setTextSize(13f);
        tvTime.setPadding(8, 0, 8, 0);
        ctrl.addView(btnPrev);
        ctrl.addView(btnPlay);
        ctrl.addView(btnNext);
        ctrl.addView(seekBar);
        ctrl.addView(tvTime);
        bar.addView(ctrl);
        root.addView(bar);

        setContentView(root);

        adapter = new TrackAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                playAt(position, 0);
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) tvTime.setText(fmt(progress / 1000));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                if (current < 0) return;
                int sec = sb.getProgress() / 1000;
                if (isFeiniu()) {
                    playAt(current, sec);   // 实时转码流不支持 seek，重开流
                } else if (mp != null) {
                    try { mp.seekTo(sb.getProgress()); } catch (Exception ignored) { }
                }
            }
        });

        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadTracks(); }
        });
        btnCfg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSettings(); }
        });
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!tracks.isEmpty()) playAt(current <= 0 ? 0 : current - 1, 0);
            }
        });
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!tracks.isEmpty()) playAt(current + 1 >= tracks.size() ? 0 : current + 1, 0);
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlay(); }
        });

        tick = new Runnable() {
            @Override public void run() {
                if (mp != null) {
                    try {
                        if (mp.isPlaying()) {
                            int pos = mp.getCurrentPosition();
                            int total = offsetSec * 1000 + pos;
                            seekBar.setProgress(total);
                            tvTime.setText(fmt(total / 1000));
                        }
                    } catch (Exception ignored) { }
                }
                handler.postDelayed(this, 500);
            }
        };
        handler.postDelayed(tick, 500);

        loadTracks();
    }

    boolean isFeiniu() {
        return !"musicgo".equals(sp.getString("mode", "feiniu"));
    }

    String baseUrl() {
        String key = isFeiniu() ? "server_feiniu" : "server_musicgo";
        String def = isFeiniu() ? DEFAULT_FEINIU : DEFAULT_MUSICGO;
        String s = sp.getString(key, def);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    void loadTracks() {
        final String base = baseUrl();
        final boolean feiniu = isFeiniu();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Track> out = new ArrayList<Track>();
                String err = null;
                try {
                    if (feiniu) {
                        String s = httpGet(base + "/tracks");
                        JSONArray arr = new JSONObject(s).optJSONArray("tracks");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject o = arr.getJSONObject(i);
                                Track t = new Track();
                                t.id = o.optString("guid");
                                t.source = "feiniu";
                                t.name = o.optString("name", "未知");
                                t.artist = o.optString("artist", "");
                                t.album = o.optString("album", "");
                                t.coverId = o.optString("coverId", "");
                                t.duration = o.optInt("duration", 0);
                                out.add(t);
                            }
                        }
                    } else {
                        int offset = 0;
                        int limit = 100;
                        while (true) {
                            String s = httpGet(base + "/music/local_music?offset=" + offset + "&limit=" + limit + "&format=json");
                            JSONObject o = new JSONObject(s);
                            JSONArray arr = o.optJSONArray("tracks");
                            if (arr != null) {
                                for (int i = 0; i < arr.length(); i++) out.add(Track.from(arr.getJSONObject(i)));
                            }
                            int total = o.optInt("total", out.size());
                            offset += limit;
                            if (arr == null || arr.length() < limit || offset >= total) break;
                        }
                    }
                } catch (Exception e) {
                    err = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String ferr = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        tracks.clear();
                        tracks.addAll(out);
                        adapter.notifyDataSetChanged();
                        if (ferr != null) {
                            Toast.makeText(MainActivity.this, "加载失败: " + ferr, Toast.LENGTH_LONG).show();
                        } else if (out.isEmpty()) {
                            Toast.makeText(MainActivity.this, "曲库为空", Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        }).start();
    }

    void playAt(int idx, int startSec) {
        if (idx < 0 || idx >= tracks.size()) return;
        Track t = tracks.get(idx);
        current = idx;
        offsetSec = startSec;
        tvNow.setText(t.name + " - " + t.artist);
        try {
            if (mp != null) { mp.reset(); mp.release(); }
        } catch (Exception ignored) { }
        final MediaPlayer player = new MediaPlayer();
        mp = player;
        player.setAudioStreamType(AudioManager.STREAM_MUSIC);
        String url;
        try {
            if (isFeiniu()) {
                url = baseUrl() + "/stream?guid=" + enc(t.id) + "&start=" + startSec;
            } else {
                url = baseUrl() + "/music/download?id=" + enc(t.id) + "&source=" + enc(t.source)
                        + "&name=" + enc(t.name) + "&artist=" + enc(t.artist) + "&stream=1";
            }
            player.setDataSource(url);
            player.prepareAsync();
        } catch (Exception e) {
            Toast.makeText(this, "播放失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer m) {
                m.start();
                btnPlay.setText(" 暂停 ");
                Track cur = tracks.get(current);
                if (isFeiniu() && cur.duration > 0) seekBar.setMax(cur.duration * 1000);
                else seekBar.setMax(m.getDuration() > 0 ? m.getDuration() : 1);
                seekBar.setProgress(offsetSec * 1000);
            }
        });
        player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(MediaPlayer m) {
                offsetSec = 0;
                if (current + 1 < tracks.size()) playAt(current + 1, 0);
                else btnPlay.setText(" 播放 ");
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer m, int what, int extra) {
                Toast.makeText(MainActivity.this, "播放失败 (" + what + "/" + extra + ")", Toast.LENGTH_SHORT).show();
                btnPlay.setText(" 播放 ");
                return true;
            }
        });
    }

    void togglePlay() {
        if (mp == null) {
            if (!tracks.isEmpty()) playAt(0, 0);
            return;
        }
        try {
            if (mp.isPlaying()) { mp.pause(); btnPlay.setText(" 播放 "); }
            else { mp.start(); btnPlay.setText(" 暂停 "); }
        } catch (Exception ignored) { }
    }

    void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 8, 24, 8);

        final RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rbFeiniu = new RadioButton(this);
        rbFeiniu.setText("飞牛音乐");
        rbFeiniu.setId(1);
        final RadioButton rbMusicgo = new RadioButton(this);
        rbMusicgo.setText("musicgo");
        rbMusicgo.setId(2);
        rg.addView(rbFeiniu);
        rg.addView(rbMusicgo);
        if (isFeiniu()) rbFeiniu.setChecked(true); else rbMusicgo.setChecked(true);
        box.addView(rg);

        TextView l1 = new TextView(this);
        l1.setText("飞牛音乐代理地址（music-proxy）");
        box.addView(l1);
        final EditText etFeiniu = new EditText(this);
        etFeiniu.setText(sp.getString("server_feiniu", DEFAULT_FEINIU));
        box.addView(etFeiniu);

        TextView l2 = new TextView(this);
        l2.setText("musicgo 地址");
        box.addView(l2);
        final EditText etMusicgo = new EditText(this);
        etMusicgo.setText(sp.getString("server_musicgo", DEFAULT_MUSICGO));
        box.addView(etMusicgo);

        new AlertDialog.Builder(this)
                .setTitle("音乐设置")
                .setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit()
                                .putString("mode", rbMusicgo.isChecked() ? "musicgo" : "feiniu")
                                .putString("server_feiniu", etFeiniu.getText().toString().trim())
                                .putString("server_musicgo", etMusicgo.getText().toString().trim())
                                .apply();
                        loadTracks();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        try { if (mp != null) mp.release(); } catch (Exception ignored) { }
        super.onDestroy();
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    static String fmt(int sec) {
        int m = sec / 60, s = sec % 60;
        return (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s;
    }

    static String httpGet(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
            }
            String body = new String(bo.toByteArray(), "UTF-8");
            if (code >= 400) throw new Exception("HTTP " + code);
            return body;
        } finally {
            c.disconnect();
        }
    }

    static class Track {
        String id, source, name, artist, album, cover, coverId;
        int duration;

        static Track from(JSONObject o) {
            Track t = new Track();
            t.id = o.optString("id");
            t.source = o.optString("source", "local");
            t.name = o.optString("name", "未知");
            t.artist = o.optString("artist", "");
            t.album = o.optString("album", "");
            t.cover = o.optString("cover", "");
            t.duration = o.optInt("duration", 0);
            return t;
        }
    }

    class TrackAdapter extends BaseAdapter {
        @Override public int getCount() { return tracks.size(); }
        @Override public Object getItem(int i) { return tracks.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row;
            if (cv instanceof LinearLayout) {
                row = (LinearLayout) cv;
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(16, 10, 16, 10);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setLayoutParams(new LinearLayout.LayoutParams(96, 96));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setTag("cover");
                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(16, 0, 0, 0);
                TextView t1 = new TextView(MainActivity.this);
                t1.setTag("t1");
                t1.setTextSize(17f);
                t1.setSingleLine(true);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                TextView t2 = new TextView(MainActivity.this);
                t2.setTag("t2");
                t2.setTextSize(13f);
                t2.setTextColor(0xFFAAAAAA);
                t2.setSingleLine(true);
                col.addView(t1);
                col.addView(t2);
                row.addView(iv);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            Track t = tracks.get(i);
            ((TextView) row.findViewWithTag("t1")).setText(t.name);
            ((TextView) row.findViewWithTag("t2")).setText(t.artist + (t.duration > 0 ? " · " + fmt(t.duration) : ""));
            ImageView cover = (ImageView) row.findViewWithTag("cover");
            String coverUrl = null;
            if (isFeiniu()) {
                if (!TextUtils.isEmpty(t.coverId)) coverUrl = baseUrl() + "/cover?coverId=" + enc(t.coverId) + "&size=200";
            } else if (!TextUtils.isEmpty(t.cover)) {
                coverUrl = baseUrl() + t.cover;
            }
            if (coverUrl != null) ImgLoader.load(coverUrl, cover);
            else cover.setImageDrawable(null);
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
                            if (cache.size() > 150) cache.clear();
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
