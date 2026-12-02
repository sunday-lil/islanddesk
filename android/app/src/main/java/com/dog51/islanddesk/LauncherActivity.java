package com.dog51.islanddesk;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 小岛桌面：KISS 风格的极简启动器 + 灵动岛开关 + 假来电入口。
 *
 * 交互：
 *   顶部搜索框输入 → 实时过滤应用
 *   点结果        → 打开应用
 *   底部三个按钮   → 灵动岛开关 / 安排假来电 / 刷新
 */
public class LauncherActivity extends android.app.Activity {

    private static final String PREF = "desk";

    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private AppAdapter adapter;
    private EditText search;
    private TextView header;
    private boolean islandRunning;

    static class AppEntry {
        String label;
        String pkg;
        Intent intent;
        Drawable icon;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_launcher);

        search = findViewById(R.id.et_search);
        header = findViewById(R.id.tv_header);
        ListView list = findViewById(R.id.lv_apps);

        adapter = new AppAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= shown.size()) return;
                AppEntry e = shown.get(position);
                try {
                    startActivity(e.intent);
                } catch (Exception ex) {
                    toast("打不开：" + e.label);
                }
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        findViewById(R.id.btn_island).setOnClickListener(v -> toggleIsland());
        findViewById(R.id.btn_call).setOnClickListener(v ->
                startActivity(new Intent(this, FakeCallActivity.class)));

        loadApps();
        updateHeader();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateHeader();
        if (search.getText().length() > 0) search.setText("");
    }

    // ------------------------------------------------------------------
    private void loadApps() {
        all.clear();
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;   // 不列出自己
            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.label = String.valueOf(ri.loadLabel(pm));
            e.icon = ri.loadIcon(pm);
            e.intent = pm.getLaunchIntentForPackage(pkg);
            if (e.intent == null) continue;
            all.add(e);
        }
        Collator c = Collator.getInstance(Locale.CHINA);
        Collections.sort(all, (x, y) -> c.compare(x.label, y.label));
        filter("");
    }

    private void filter(String q) {
        shown.clear();
        String key = q == null ? "" : q.trim().toLowerCase();
        for (AppEntry e : all) {
            if (key.isEmpty() || e.label.toLowerCase().contains(key) || e.pkg.toLowerCase().contains(key)) {
                shown.add(e);
            }
        }
        if (shown.isEmpty() && !key.isEmpty()) {
            AppEntry none = new AppEntry();
            none.label = "没有匹配的应用";
            shown.add(none);
        }
        adapter.notifyDataSetChanged();
    }

    private void updateHeader() {
        islandRunning = IslandService.isRunning();
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        String date = new SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(new Date());
        header.setText(time + "  ·  " + date + "  —  灵动岛" + (islandRunning ? "已开" : "已关"));
    }

    private void toggleIsland() {
        if (!islandRunning) {
            if (!IslandService.canDraw(this)) {
                toast("先去「设置 → 更多设置 → 权限管理 → 小岛桌面」打开悬浮窗");
                return;
            }
            startService(new Intent(this, IslandService.class));
            toast("灵动岛已开启");
        } else {
            stopService(new Intent(this, IslandService.class));
            toast("灵动岛已关闭");
        }
        header.postDelayed(this::updateHeader, 300);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int i) {
            return shown.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            if (convertView == null) {
                row = new LinearLayout(LauncherActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(20), dp(12), dp(20), dp(12));

                ImageView icon = new ImageView(LauncherActivity.this);
                icon.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
                icon.setTag("icon");

                TextView label = new TextView(LauncherActivity.this);
                label.setTextColor(0xFFEDEDED);
                label.setTextSize(16);
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.leftMargin = dp(16);
                label.setLayoutParams(lp);
                label.setTag("label");

                row.addView(icon);
                row.addView(label);
            } else {
                row = (LinearLayout) convertView;
            }

            AppEntry e = shown.get(position);
            ImageView icon = (ImageView) row.findViewWithTag("icon");
            TextView label = (TextView) row.findViewWithTag("label");
            if (e.pkg == null) {
                icon.setVisibility(View.GONE);
                label.setTextColor(0xFF666666);
            } else {
                icon.setVisibility(View.VISIBLE);
                icon.setImageDrawable(e.icon);
                label.setTextColor(0xFFEDEDED);
            }
            label.setText(e.label);
            return row;
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
