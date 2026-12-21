package com.cheji.emby;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 主界面：底部导航（媒体库 / 搜索 / 服务器 / 设置），仿 VidHub */
public class MainActivity extends Activity {

    FrameLayout container;
    LinearLayout tabBar;
    final TextView[] tabs = new TextView[4];
    final String[] labels = {"媒体库", "搜索", "服务器", "设置"};
    int cur = -1;

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Cfg.migrate(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF17101F);

        container = new FrameLayout(this);
        root.addView(container, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout outer = new LinearLayout(this);
        outer.setPadding(dp(this, 12), dp(this, 4), dp(this, 12), dp(this, 12));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundResource(R.drawable.nav_bg);
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(this, 52)));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setTextSize(15f);
            tv.setGravity(Gravity.CENTER);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            tv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchTab(idx); }
            });
            tabs[i] = tv;
            bar.addView(tv);
        }
        outer.addView(bar);
        root.addView(outer);
        setContentView(root);

        if (Cfg.servers(this).length() == 0) switchTab(2);
        else switchTab(0);
    }

    public void switchTab(int i) {
        if (i == cur) return;
        cur = i;
        for (int k = 0; k < 4; k++) {
            tabs[k].setTextColor(k == i ? 0xFF111111 : 0xFF8A8A8A);
            tabs[k].getPaint().setFakeBoldText(k == i);
            tabs[k].invalidate();
        }
        container.removeAllViews();
        View v;
        if (i == 0) v = new WallTab(this).build();
        else if (i == 1) v = new SearchTab().build(this);
        else if (i == 2) v = new ServerTab(this).build();
        else v = new SettingsTab().build(this);
        container.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public void onBackPressed() {
        if (cur != 0) switchTab(0);
        else super.onBackPressed();
    }
}
