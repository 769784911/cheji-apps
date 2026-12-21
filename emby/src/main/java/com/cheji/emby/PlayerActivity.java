package com.cheji.emby;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.UUID;

/** 播放页：4.2.2 能解 h264/aac；其余一律让 Emby 转码成 720p HLS */
public class PlayerActivity extends Activity {

    VideoView videoView;
    TextView status;
    String itemId, title;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        itemId = getIntent().getStringExtra("id");
        title = getIntent().getStringExtra("title");

        FrameLayout root = new FrameLayout(this);
        videoView = new VideoView(this);
        root.addView(videoView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        status = new TextView(this);
        status.setText("正在准备播放…");
        status.setTextColor(0xFFFFFFFF);
        status.setTextSize(16f);
        status.setPadding(24, 12, 24, 12);
        status.setBackgroundColor(0x66000000);
        root.addView(status, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));
        setContentView(root);

        final String server = Cfg.server(this);
        new Thread(new Runnable() {
            @Override public void run() {
                String err = null, url = null, info = null;
                try {
                    String json = Cfg.get(PlayerActivity.this, "/Items/" + itemId + "/PlaybackInfo");
                    JSONObject o = new JSONObject(json);
                    JSONArray ms = o.optJSONArray("MediaSources");
                    String msId = "", container = "", vcodec = "", acodec = "";
                    if (ms != null && ms.length() > 0) {
                        JSONObject m = ms.getJSONObject(0);
                        msId = m.optString("Id");
                        container = m.optString("Container");
                        JSONArray streams = m.optJSONArray("MediaStreams");
                        if (streams != null) {
                            for (int i = 0; i < streams.length(); i++) {
                                JSONObject s = streams.getJSONObject(i);
                                String type = s.optString("Type");
                                if ("Video".equals(type) && vcodec.isEmpty()) vcodec = s.optString("Codec");
                                if ("Audio".equals(type) && acodec.isEmpty()) acodec = s.optString("Codec");
                            }
                        }
                    }
                    boolean direct = "h264".equals(vcodec)
                            && ("mp4".equals(container) || "mov".equals(container) || "ts".equals(container))
                            && (acodec.isEmpty() || "aac".equals(acodec) || "mp3".equals(acodec));
                    String tok = Cfg.token(PlayerActivity.this);
                    if (direct) {
                        url = server + "/Videos/" + itemId + "/stream." + container + "?static=true&MediaSourceId=" + msId + "&api_key=" + tok;
                        info = "直连 " + container + "/" + vcodec;
                    } else {
                        String psid = UUID.randomUUID().toString().replace("-", "");
                        url = server + "/Videos/" + itemId + "/main.m3u8?MediaSourceId=" + msId
                                + "&DeviceId=cheji&PlaySessionId=" + psid
                                + "&VideoCodec=h264&AudioCodec=aac&MaxStreamingBitrate=4000000"
                                + "&MaxWidth=1280&MaxHeight=720&VideoBitrate=3000000&SegmentContainer=ts"
                                + "&api_key=" + tok;
                        info = "转码 720p（" + container + "/" + vcodec + "）";
                    }
                } catch (Exception e) {
                    err = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String furl = url, ferr = err, finfo = info;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (ferr != null) {
                            status.setText("播放失败: " + ferr);
                            return;
                        }
                        status.setText((title != null ? title + "  " : "") + (finfo != null ? "[" + finfo + "]" : ""));
                        play(furl);
                    }
                });
            }
        }).start();
    }

    void play(String url) {
        MediaController mc = new MediaController(this);
        mc.setAnchorView(videoView);
        videoView.setMediaController(mc);
        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) { mp.start(); }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                status.setText("播放失败 (" + what + "/" + extra + ")");
                Toast.makeText(PlayerActivity.this, "播放失败 (" + what + "/" + extra + ")", Toast.LENGTH_LONG).show();
                return true;
            }
        });
        videoView.setVideoURI(Uri.parse(url));
        videoView.requestFocus();
    }
}
