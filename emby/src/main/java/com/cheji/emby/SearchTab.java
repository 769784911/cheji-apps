package com.cheji.emby;

import android.app.Activity;
import android.content.Intent;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 搜索 Tab */
class SearchTab {

    static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    View build(final Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF171020);
        root.setPadding(dp(act, 14), dp(act, 14), dp(act, 14), dp(act, 14));

        TextView title = new TextView(act);
        title.setText("搜索");
        title.setTextSize(21f);
        title.setTextColor(0xFFFFFFFF);
        title.setPadding(0, 0, 0, dp(act, 10));
        root.addView(title);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        final EditText et = new EditText(act);
        et.setHint("电影 / 剧集 关键字");
        et.setHintTextColor(0xFF8A7F9E);
        et.setTextColor(0xFFFFFFFF);
        et.setSingleLine(true);
        et.setTextSize(16f);
        et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btn = new TextView(act);
        btn.setText("搜索");
        btn.setTextSize(16f);
        btn.setTextColor(0xFFFFFFFF);
        btn.setBackgroundResource(R.drawable.chip_bg);
        btn.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), dp(act, 8));
        row.addView(et);
        row.addView(btn);
        root.addView(row);

        TextView hint = new TextView(act);
        hint.setText("支持中文片名，例如：镖人、动物城、庆余年");
        hint.setTextSize(13f);
        hint.setTextColor(0xFF8A7F9E);
        hint.setPadding(0, dp(act, 12), 0, 0);
        root.addView(hint);

        View.OnClickListener go = new View.OnClickListener() {
            @Override public void onClick(View v) {
                String q = et.getText().toString().trim();
                if (q.isEmpty()) {
                    Toast.makeText(act, "请输入关键字", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent it = new Intent(act, ListActivity.class);
                it.putExtra("mode", "search");
                it.putExtra("query", q);
                it.putExtra("title", "搜索: " + q);
                act.startActivity(it);
            }
        };
        btn.setOnClickListener(go);
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    String q = et.getText().toString().trim();
                    if (!q.isEmpty()) {
                        Intent it = new Intent(act, ListActivity.class);
                        it.putExtra("mode", "search");
                        it.putExtra("query", q);
                        it.putExtra("title", "搜索: " + q);
                        act.startActivity(it);
                    }
                    return true;
                }
                return false;
            }
        });
        return root;
    }
}
