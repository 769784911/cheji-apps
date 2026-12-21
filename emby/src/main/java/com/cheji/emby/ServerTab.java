package com.cheji.emby;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.text.InputType;
import android.text.TextUtils;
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

/** 服务器 Tab：影视服务器卡片墙 */
class ServerTab {

    final Activity act;
    final LinearLayout root;
    GridView grid;
    List<JSONObject> list = new ArrayList<JSONObject>();
    ServerAdapter adapter;

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    ServerTab(Activity a) {
        act = a;
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF3F4F7);
    }

    View build() {
        LinearLayout header = new LinearLayout(act);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(0xFFFFFFFF);
        header.setPadding(dp(act, 8), dp(act, 6), dp(act, 8), dp(act, 6));
        TextView btnAdd = new TextView(act);
        btnAdd.setText("＋");
        btnAdd.setTextSize(26f);
        btnAdd.setTextColor(0xFF333333);
        btnAdd.setGravity(Gravity.CENTER);
        btnAdd.setPadding(dp(act, 12), 0, dp(act, 12), dp(act, 4));
        TextView title = new TextView(act);
        title.setText("影视服务器");
        title.setTextSize(20f);
        title.setTextColor(0xFF111111);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnRefresh = new TextView(act);
        btnRefresh.setText("刷新");
        btnRefresh.setTextSize(16f);
        btnRefresh.setTextColor(0xFF333333);
        btnRefresh.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
        header.addView(btnAdd);
        header.addView(title);
        header.addView(btnRefresh);
        root.addView(header);

        grid = new GridView(act);
        grid.setNumColumns(2);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(act, 10));
        grid.setVerticalSpacing(dp(act, 12));
        grid.setPadding(dp(act, 12), dp(act, 12), dp(act, 12), dp(act, 12));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setVerticalScrollBarEnabled(false);
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        adapter = new ServerAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                final JSONObject s = list.get(position);
                Cfg.setActive(act, s.optString("id"));
                if (act instanceof MainActivity) ((MainActivity) act).switchTab(0);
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
        reload();
        if (Cfg.servers(act).length() == 0) showEditDialog(null);
        return root;
    }

    void reload() {
        list.clear();
        JSONArray a = Cfg.servers(act);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) list.add(o);
        }
        adapter.notifyDataSetChanged();
    }

    void showServerMenu(final JSONObject s) {
        final String[] items = {"重命名", "修改账号密码", "刷新统计", "删除"};
        new AlertDialog.Builder(act)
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
                JSONObject cur = Cfg.findById(act, s.optString("id"));
                if (cur == null) return;
                try {
                    if (cur.optString("token").isEmpty()) Cfg.login(act, cur);
                    Cfg.fetchStats(act, cur);
                } catch (Exception e) { }
                act.runOnUiThread(new Runnable() { @Override public void run() { reload(); } });
            }
        }).start();
    }

    void renameDialog(final JSONObject s) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(act, 20), dp(act, 8), dp(act, 20), dp(act, 8));
        final EditText et = new EditText(act);
        et.setText(s.optString("name"));
        box.addView(et);
        new AlertDialog.Builder(act).setTitle("服务器名称").setView(box)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try { s.put("name", et.getText().toString().trim()); } catch (Exception ignored) { }
                        Cfg.upsert(act, s);
                        reload();
                    }
                }).setNegativeButton("取消", null).show();
    }

    void deleteDialog(final JSONObject s) {
        new AlertDialog.Builder(act)
                .setTitle("删除服务器")
                .setMessage("确定删除「" + s.optString("name") + "」吗？")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Cfg.removeServer(act, s.optString("id"));
                        reload();
                    }
                }).setNegativeButton("取消", null).show();
    }

    void showEditDialog(final JSONObject existing) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(act, 20), dp(act, 8), dp(act, 20), dp(act, 8));

        TextView l0 = new TextView(act); l0.setText("名称（可选）"); box.addView(l0);
        final EditText etName = new EditText(act);
        etName.setText(existing != null ? existing.optString("name") : "");
        etName.setHint("例如：家小 / 115观影");
        etName.setSingleLine(true);
        box.addView(etName);

        TextView l1 = new TextView(act); l1.setText("Emby 服务器地址"); box.addView(l1);
        final EditText etUrl = new EditText(act);
        etUrl.setSingleLine(true);
        etUrl.setTextSize(14f);
        etUrl.setText(existing != null ? existing.optString("url") : Cfg.DEF_SERVER);
        box.addView(etUrl);

        TextView l2 = new TextView(act); l2.setText("用户名"); box.addView(l2);
        final EditText etUser = new EditText(act);
        etUser.setSingleLine(true);
        etUser.setText(existing != null ? existing.optString("user") : "");
        box.addView(etUser);

        TextView l3 = new TextView(act); l3.setText("密码"); box.addView(l3);
        final EditText etPass = new EditText(act);
        etPass.setSingleLine(true);
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etPass.setText(existing != null ? existing.optString("pass") : "");
        box.addView(etPass);

        final AlertDialog dlg = new AlertDialog.Builder(act)
                .setTitle(existing == null ? "添加影视服务器" : "修改账号密码")
                .setView(box)
                .setPositiveButton("登录", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();
        dlg.getWindow().setLayout((int) (act.getResources().getDisplayMetrics().widthPixels * 0.92),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String rawUrl = etUrl.getText().toString();
                final String url = Cfg.normalize(rawUrl);
                String user = etUser.getText().toString().trim();
                String pass = etPass.getText().toString();
                if (user.isEmpty()) { Toast.makeText(act, "请填用户名", Toast.LENGTH_SHORT).show(); return; }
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
                            Cfg.login(act, srv);
                            Cfg.fetchStats(act, srv);
                        } catch (Exception e) {
                            err = e.getMessage() != null ? e.getMessage() : e.toString();
                        }
                        final String ferr = err;
                        act.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (ferr != null) {
                                    Toast.makeText(act, ferr, Toast.LENGTH_LONG).show();
                                    if (dlg.isShowing()) {
                                        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setText("登录");
                                        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    }
                                } else {
                                    dlg.dismiss();
                                    Cfg.setActive(act, srv.optString("id"));
                                    reload();
                                    if (act instanceof MainActivity) ((MainActivity) act).switchTab(0);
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
            boolean active = s.optString("id").equals(Cfg.activeId(act));

            LinearLayout card;
            if (cv instanceof LinearLayout) {
                card = (LinearLayout) cv;
            } else {
                card = new LinearLayout(act);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(act, 14), dp(act, 12), dp(act, 14), dp(act, 12));
                card.setLayoutParams(new AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView icon = new TextView(act);
                icon.setTag("icon");
                icon.setText("▶");
                icon.setTextSize(11f);
                icon.setTextColor(Color.WHITE);
                icon.setGravity(Gravity.CENTER);
                icon.setBackgroundResource(R.drawable.icon_circle);
                card.addView(icon, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

                TextView name = new TextView(act);
                name.setTag("name");
                name.setTextSize(19f);
                name.setTextColor(0xFF111111);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0, dp(act, 8), 0, 0);
                card.addView(name);

                TextView url = new TextView(act);
                url.setTag("url");
                url.setTextSize(12f);
                url.setTextColor(0xFF666666);
                url.setSingleLine(true);
                url.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                url.setPadding(0, dp(act, 2), 0, 0);
                card.addView(url);

                TextView cnt = new TextView(act);
                cnt.setTag("cnt");
                cnt.setTextSize(13f);
                cnt.setTextColor(0xFF333333);
                cnt.setPadding(0, dp(act, 6), 0, 0);
                card.addView(cnt);

                LinearLayout foot = new LinearLayout(act);
                foot.setOrientation(LinearLayout.HORIZONTAL);
                foot.setPadding(0, dp(act, 10), 0, 0);
                TextView tag = new TextView(act);
                tag.setText("Emby");
                tag.setTextSize(13f);
                tag.setTextColor(0xFF888888);
                tag.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView ago = new TextView(act);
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
