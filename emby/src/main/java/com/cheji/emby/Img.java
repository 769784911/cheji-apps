package com.cheji.emby;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 简单的封面图内存缓存加载器 */
final class Img {
    static final HashMap<String, Bitmap> cache = new HashMap<String, Bitmap>();
    static final HashMap<ImageView, String> pending = new HashMap<ImageView, String>();
    static final ExecutorService pool = Executors.newFixedThreadPool(3);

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
                        synchronized (cache) {
                            if (cache.size() > 300) cache.clear();
                            cache.put(url, bm);
                        }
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
