package com.cheji.emby;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** 设置 Tab */
class SettingsTab {

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    View build(final Activity act) {
        ScrollView scroll = new ScrollView(act);
        scroll.setBackgroundColor(0xFF171020);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 20));
        scroll.addView(root);

        TextView title = new TextView(act);
        title.setText("设置");
        title.setTextSize(21f);
        title.setTextColor(0xFFFFFFFF);
        title.setPadding(0, 0, 0, dp(act, 14));
        root.addView(title);

        JSONObject s = Cfg.active(act);
        root.addView(item(act, "当前服务器", s != null ? s.optString("name") : "未选择"));
        root.addView(item(act, "地址", s != null ? s.optString("url") : "-"));
        root.addView(item(act, "账号", s != null ? s.optString("user") : "-"));

        TextView clear = item(act, "清除封面缓存", "点这里");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Img.cache.clear();
                Toast.makeText(act, "已清除", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(clear);

        TextView about = item(act, "关于", "车机 Emby v1.4 · 安卓 4.2.2 适配");
        root.addView(about);

        TextView help = new TextView(act);
        help.setText("提示：在「服务器」页添加/切换 Emby 服务器；在「媒体库」页看海报墙，点海报播放。");
        help.setTextSize(13f);
        help.setTextColor(0xFF8A7F9E);
        help.setPadding(0, dp(act, 16), 0, 0);
        root.addView(help);

        return scroll;
    }

    TextView item(Activity act, String k, String v) {
        TextView tv = new TextView(act);
        tv.setText(k + "：" + v);
        tv.setTextSize(16f);
        tv.setTextColor(0xFFE8E0F2);
        tv.setPadding(0, dp(act, 12), 0, dp(act, 12));
        return tv;
    }
}
