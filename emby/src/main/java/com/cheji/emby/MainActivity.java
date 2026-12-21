package com.cheji.emby;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Color;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

/** 首页：影视服务器列表（仿卡片墙） */
public class MainActivity extends Activity {

    GridView grid;
    List<JSONObject> list = new ArrayList<JSONObject>();
    ServerAdapter adapter;

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Cfg.migrate(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF3F4F7);

        // 顶栏
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(0xFFFFFFFF);
        header.setPadding(dp(this, 8), dp(this, 6), dp(this, 8), dp(this, 6));
        TextView btnAdd = new TextView(this);
        btnAdd.setText("＋");
        btnAdd.setTextSize(26f);
        btnAdd.setTextColor(0xFF333333);
        btnAdd.setGravity(Gravity.CENTER);
        btnAdd.setPadding(dp(this, 12), 0, dp(this, 12), dp(this, 4));
        TextView title = new TextView(this);
        title.setText("影视服务器");
        title.setTextSize(20f);
        title.setTextColor(0xFF111111);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnRefresh = new TextView(this);
        btnRefresh.setText("刷新");
        btnRefresh.setTextSize(16f);
        btnRefresh.setTextColor(0xFF333333);
        btnRefresh.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
        header.addView(btnAdd);
        header.addView(title);
        header.addView(btnRefresh);
        root.addView(header);

        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(this, 10));
        grid.setVerticalSpacing(dp(this, 12));
        grid.setPadding(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new ServerAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                final JSONObject s = list.get(position);
                Cfg.setActive(MainActivity.this, s.optString("id"));
                startActivity(new Intent(MainActivity.this, HomeActivity.class));
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showServerMenu(list.get(position));
                return true;
            }
        });
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showEditDialog(null); }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { reload(); }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
        if (Cfg.servers(this).length() == 0) showEditDialog(null);
    }

    void reload() {
        list.clear();
        JSONArray a = Cfg.servers(this);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) list.add(o);
        }
        adapter.notifyDataSetChanged();
    }

    void showServerMenu(final JSONObject s) {
        final String[] items = {"重命名", "修改账号密码", "刷新统计", "删除"};
        new AlertDialog.Builder(this)
                .setTitle(s.optString("name"))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) renameDialog(s);
                        else if (which == 1) showEditDialog(s);
                        else if (which == 2) refreshStats(s);
                        else deleteDialog(s);
                    }
                }).show();
    }

    void refreshStats(final JSONObject s) {
        new Thread(new Runnable() {
            @Override public void run() {
                JSONObject cur = Cfg.findById(MainActivity.this, s.optString("id"));
                if (cur == null) return;
                try {
                    if (cur.optString("token").isEmpty()) Cfg.login(MainActivity.this, cur);
                    Cfg.fetchStats(MainActivity.this, cur);
                } catch (Exception e) { }
                runOnUiThread(new Runnable() { @Override public void run() { reload(); } });
            }
        }).start();
    }

    void renameDialog(final JSONObject s) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(this, 20), dp(this, 8), dp(this, 20), dp(this, 8));
        final EditText et = new EditText(this);
        et.setText(s.optString("name"));
        box.addView(et);
        new AlertDialog.Builder(this).setTitle("服务器名称").setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try { s.put("name", et.getText().toString().trim()); } catch (Exception ignored) { }
                        Cfg.upsert(MainActivity.this, s);
                        reload();
                    }
                }).setNegativeButton("取消", null).show();
    }

    void deleteDialog(final JSONObject s) {
        new AlertDialog.Builder(this)
                .setTitle("删除服务器")
                .setMessage("确定删除「" + s.optString("name") + "」吗？")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Cfg.removeServer(MainActivity.this, s.optString("id"));
                        reload();
                    }
                }).setNegativeButton("取消", null).show();
    }

    /** 添加 / 编辑服务器 */
    void showEditDialog(final JSONObject existing) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(this, 20), dp(this, 8), dp(this, 20), dp(this, 8));

        TextView l0 = new TextView(this); l0.setText("名称（可选）"); box.addView(l0);
        final EditText etName = new EditText(this);
        etName.setText(existing != null ? existing.optString("name") : "");
        etName.setHint("例如：家小 / 115观影");
        etName.setSingleLine(true);
        box.addView(etName);

        TextView l1 = new TextView(this); l1.setText("Emby 服务器地址"); box.addView(l1);
        final EditText etUrl = new EditText(this);
        etUrl.setSingleLine(true);
        etUrl.setTextSize(14f);
        etUrl.setText(existing != null ? existing.optString("url") : Cfg.DEF_SERVER);
        box.addView(etUrl);

        TextView l2 = new TextView(this); l2.setText("用户名"); box.addView(l2);
        final EditText etUser = new EditText(this);
        etUser.setSingleLine(true);
        etUser.setText(existing != null ? existing.optString("user") : "");
        box.addView(etUser);

        TextView l3 = new TextView(this); l3.setText("密码"); box.addView(l3);
        final EditText etPass = new EditText(this);
        etPass.setSingleLine(true);
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etPass.setText(existing != null ? existing.optString("pass") : "");
        box.addView(etPass);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "添加影视服务器" : "修改账号密码")
                .setView(box)
                .setPositiveButton("登录", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();
        dlg.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        // 自己接管点击，避免登录失败就关窗
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String rawUrl = etUrl.getText().toString();
                final String url = Cfg.normalize(rawUrl);
                String user = etUser.getText().toString().trim();
                String pass = etPass.getText().toString();
                if (user.isEmpty()) { Toast.makeText(MainActivity.this, "请填用户名", Toast.LENGTH_SHORT).show(); return; }
                String name = etName.getText().toString().trim();
                if (name.isEmpty()) name = url.replace("http://", "").replace("https://", "");
                final JSONObject srv;
                try {
                    srv = existing != null ? existing : new JSONObject();
                    if (existing == null) srv.put("id", Cfg.newId());
                    srv.put("name", name);
                    srv.put("url", url);
                    srv.put("user", user);
                    srv.put("pass", pass);
                } catch (Exception e) { return; }
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setText("登录中…");
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                new Thread(new Runnable() {
                    @Override public void run() {
                        String err = null;
                        try {
                            Cfg.login(MainActivity.this, srv);
                            Cfg.fetchStats(MainActivity.this, srv);
                        } catch (Exception e) {
                            err = e.getMessage() != null ? e.getMessage() : e.toString();
                        }
                        final String ferr = err;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (ferr != null) {
                                    Toast.makeText(MainActivity.this, ferr, Toast.LENGTH_LONG).show();
                                    if (dlg.isShowing()) {
                                        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setText("登录");
                                        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    }
                                } else {
                                    dlg.dismiss();
                                    Cfg.setActive(MainActivity.this, srv.optString("id"));
                                    reload();
                                    startActivity(new Intent(MainActivity.this, HomeActivity.class));
                                }
                            }
                        });
                    }
                }).start();
            }
        });
    }

    static String ago(long ts) {
        if (ts <= 0) return "";
        long d = (System.currentTimeMillis() - ts) / 86400000L;
        if (d <= 0) return "今天";
        if (d == 1) return "昨天";
        if (d < 30) return d + "天前";
        if (d < 365) return (d / 30) + "个月前";
        return (d / 365) + "年前";
    }

    class ServerAdapter extends BaseAdapter {
        @Override public int getCount() { return list.size(); }
        @Override public Object getItem(int i) { return list.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View cv, ViewGroup parent) {
            JSONObject s = list.get(i);
            boolean active = s.optString("id").equals(Cfg.activeId(MainActivity.this));

            LinearLayout card;
            if (cv instanceof LinearLayout) {
                card = (LinearLayout) cv;
            } else {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(MainActivity.this, 14), dp(MainActivity.this, 12),
                        dp(MainActivity.this, 14), dp(MainActivity.this, 12));
                card.setLayoutParams(new AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView icon = new TextView(MainActivity.this);
                icon.setTag("icon");
                icon.setText("▶");
                icon.setTextSize(11f);
                icon.setTextColor(Color.WHITE);
                icon.setGravity(Gravity.CENTER);
                icon.setBackgroundResource(R.drawable.icon_circle);
                card.addView(icon, new LinearLayout.LayoutParams(dp(MainActivity.this, 24), dp(MainActivity.this, 24)));

                TextView name = new TextView(MainActivity.this);
                name.setTag("name");
                name.setTextSize(19f);
                name.setTextColor(0xFF111111);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0, dp(MainActivity.this, 8), 0, 0);
                card.addView(name);

                TextView url = new TextView(MainActivity.this);
                url.setTag("url");
                url.setTextSize(12f);
                url.setTextColor(0xFF666666);
                url.setSingleLine(true);
                url.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                url.setPadding(0, dp(MainActivity.this, 2), 0, 0);
                card.addView(url);

                TextView cnt = new TextView(MainActivity.this);
                cnt.setTag("cnt");
                cnt.setTextSize(13f);
                cnt.setTextColor(0xFF333333);
                cnt.setPadding(0, dp(MainActivity.this, 6), 0, 0);
                card.addView(cnt);

                LinearLayout foot = new LinearLayout(MainActivity.this);
                foot.setOrientation(LinearLayout.HORIZONTAL);
                foot.setPadding(0, dp(MainActivity.this, 10), 0, 0);
                TextView tag = new TextView(MainActivity.this);
                tag.setText("Emby");
                tag.setTextSize(13f);
                tag.setTextColor(0xFF888888);
                tag.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView ago = new TextView(MainActivity.this);
                ago.setTag("ago");
                ago.setTextSize(12f);
                ago.setTextColor(0xFF999999);
                foot.addView(tag);
                foot.addView(ago);
                card.addView(foot);
            }

            card.setBackgroundResource(active ? R.drawable.card_bg_sel : R.drawable.card_bg);
            ((TextView) card.findViewWithTag("name")).setText(s.optString("name"));
            ((TextView) card.findViewWithTag("url")).setText(s.optString("url"));
            int mv = s.optInt("movies", 0), sv = s.optInt("series", 0);
            DecimalFormat f = new DecimalFormat("#,###");
            ((TextView) card.findViewWithTag("cnt")).setText(
                    (mv == 0 && sv == 0) ? "点右上刷新统计" : "电影: " + f.format(mv) + "  剧集: " + f.format(sv));
            ((TextView) card.findViewWithTag("ago")).setText(ago(s.optLong("ts", 0)));
            return card;
        }
    }
}
