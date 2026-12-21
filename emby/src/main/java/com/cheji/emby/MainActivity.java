package com.cheji.emby;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 车机 Emby：账号密码登录，列出当前用户的媒体库，进入后选片播放 */
public class MainActivity extends Activity {

    ListView listView;
    List<JSONObject> libs = new ArrayList<JSONObject>();
    LibAdapter adapter;
    SharedPreferences sp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = Cfg.sp(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(16, 8, 16, 8);
        TextView title = new TextView(this);
        title.setText("车机 Emby");
        title.setTextSize(20f);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView btnUser = new TextView(this);
        btnUser.setText(" 账号 ");
        btnUser.setTextSize(16f);
        btnUser.setPadding(16, 12, 16, 12);
        TextView btnRefresh = new TextView(this);
        btnRefresh.setText(" 刷新 ");
        btnRefresh.setTextSize(16f);
        btnRefresh.setPadding(16, 12, 16, 12);
        header.addView(title);
        header.addView(btnUser);
        header.addView(btnRefresh);
        root.addView(header);

        listView = new ListView(this);
        listView.setDivider(null);
        root.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        adapter = new LibAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                JSONObject o = libs.get(position);
                Intent it = new Intent(MainActivity.this, ListActivity.class);
                it.putExtra("mode", "lib");
                it.putExtra("parentId", o.optString("Id"));
                it.putExtra("title", o.optString("Name"));
                it.putExtra("collType", o.optString("CollectionType"));
                startActivity(it);
            }
        });
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { load(); }
        });
        btnUser.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSettings(); }
        });

        if (Cfg.user(this).isEmpty()) showSettings();
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (libs.isEmpty() && !Cfg.user(this).isEmpty()) load();
    }

    void load() {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<JSONObject> out = new ArrayList<JSONObject>();
                String err = null;
                try {
                    String body = Cfg.get(MainActivity.this, "/Users/" + Cfg.userId(MainActivity.this) + "/Views");
                    JSONArray arr = new JSONObject(body).optJSONArray("Items");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) out.add(arr.getJSONObject(i));
                } catch (Exception e) {
                    err = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String ferr = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        libs.clear();
                        libs.addAll(out);
                        adapter.notifyDataSetChanged();
                        if (ferr != null) {
                            Toast.makeText(MainActivity.this, ferr, Toast.LENGTH_LONG).show();
                            if (Cfg.user(MainActivity.this).isEmpty() || Cfg.token(MainActivity.this).isEmpty()) showSettings();
                        }
                    }
                });
            }
        }).start();
    }

    void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 8, 24, 8);
        TextView l0 = new TextView(this); l0.setText("Emby 服务器地址"); box.addView(l0);
        final EditText etServer = new EditText(this);
        etServer.setTextSize(14f);
        etServer.setSingleLine(true);
        etServer.setText(Cfg.server(this));
        box.addView(etServer);
        TextView l1 = new TextView(this); l1.setText("Emby 用户名"); box.addView(l1);
        final EditText etUser = new EditText(this);
        etUser.setText(Cfg.user(this));
        box.addView(etUser);
        TextView l2 = new TextView(this); l2.setText("密码"); box.addView(l2);
        final EditText etPass = new EditText(this);
        etPass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etPass.setText(Cfg.pass(this));
        box.addView(etPass);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Emby 登录")
                .setView(box)
                .setPositiveButton("登录", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sp.edit().putString("server", Cfg.normalize(etServer.getText().toString()))
                                .putString("user", etUser.getText().toString().trim())
                                .putString("pass", etPass.getText().toString())
                                .remove("token").remove("userId").apply();
                        load();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    class LibAdapter extends BaseAdapter {
        @Override public int getCount() { return libs.size(); }
        @Override public Object getItem(int i) { return libs.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row;
            if (cv instanceof LinearLayout) {
                row = (LinearLayout) cv;
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(24, 18, 24, 18);
                TextView t1 = new TextView(MainActivity.this);
                t1.setTag("t1");
                t1.setTextSize(19f);
                TextView t2 = new TextView(MainActivity.this);
                t2.setTag("t2");
                t2.setTextSize(13f);
                t2.setTextColor(0xFFAAAAAA);
                row.addView(t1);
                row.addView(t2);
            }
            JSONObject o = libs.get(i);
            String name = o.optString("Name");
            String type = o.optString("CollectionType");
            if (TextUtils.isEmpty(type)) type = "mixed";
            ((TextView) row.findViewWithTag("t1")).setText(name);
            ((TextView) row.findViewWithTag("t2")).setText(type);
            return row;
        }
    }
}
