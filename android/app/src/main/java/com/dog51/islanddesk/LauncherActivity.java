package com.dog51.islanddesk;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 小岛桌面 —— iOS 主屏风格：
 *   4 列图标网格 + 页码点 + 半透明 Dock + 底部搜索胶囊
 *   大时钟不放在主屏（那是锁屏的东西），时间由灵动岛承担
 *
 * 低占用：GridView 复用 item、图标在载入时缓存、搜索只在文本变化时过滤。
 */
public class LauncherActivity extends Activity {

    private static final int DOCK_SIZE = 4;
    private static final int PAGE_SIZE = 16;   // 4 行 × 4 列（可见区域正好放满）

    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> page = new ArrayList<>();
    private final List<AppEntry> dock = new ArrayList<>();

    private AppAdapter adapter;
    private GridView grid;
    private EditText search;
    private LinearLayout dockBar, dots;
    private boolean islandRunning;
    private int currentPage = 0;
    private long lastSwipeAt = 0L;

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
        grid = findViewById(R.id.gv_apps);
        dockBar = findViewById(R.id.ll_dock);
        dots = findViewById(R.id.ll_dots);

        adapter = new AppAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                // 刚刚切过页 → 认为是滑动误触，直接忽略
                if (System.currentTimeMillis() - lastSwipeAt < 320) return;
                if (position < 0 || position >= page.size()) return;
                AppEntry e = page.get(position);
                openApp(e, true);
            }
        });

        setupSwipe();

        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < page.size()) showAppMenu(page.get(position));
            return true;
        });

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filter(s.toString());
            }

            public void afterTextChanged(Editable s) {
            }
        });

        findViewById(R.id.btn_island).setOnClickListener(v -> toggleIsland());
        findViewById(R.id.btn_call).setOnClickListener(v ->
                startActivity(new Intent(this, FakeCallActivity.class)));

        loadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        islandRunning = IslandService.isRunning();
        if (search.getText().length() > 0) search.setText("");
        refreshDots();
    }

    // ------------------------------------------------------------------
    private void loadApps() {
        all.clear();
        android.content.pm.PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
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

        // Dock 取最常用的四个（这里用已安装的固定四类）
        String[] prefer = {"com.tencent.mm", "com.android.dialer", "com.android.mms",
                "com.android.camera", "tv.danmaku.bili", "com.deepseek.chat"};
        dock.clear();
        for (String p : prefer) {
            for (AppEntry e : all) {
                if (e.pkg.equals(p) && dock.size() < DOCK_SIZE) {
                    dock.add(e);
                    break;
                }
            }
        }
        for (AppEntry e : all) {
            if (dock.size() >= DOCK_SIZE) break;
            if (!dock.contains(e)) dock.add(e);
        }

        buildDock();
        filter("");
    }

    private void buildDock() {
        dockBar.removeAllViews();
        for (AppEntry e : dock) {
            dockBar.addView(makeIconView(e, true));
        }
    }

    private View makeIconView(AppEntry e, boolean inDock) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                inDock ? dp(64) : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (inDock) {
            lp.leftMargin = dp(6);
            lp.rightMargin = dp(6);
            lp.gravity = Gravity.CENTER;
        }
        box.setLayoutParams(lp);

        ImageView iv = new ImageView(this);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(58), dp(58)));
        iv.setImageDrawable(e.icon);
        box.addView(iv);

        if (!inDock) {
            TextView tv = new TextView(this);
            tv.setText(e.label);
            tv.setTextColor(AppleTokens.LABEL);
            tv.setTextSize(11);
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(1);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(6);
            tv.setLayoutParams(tlp);
            box.addView(tv);
        }

        box.setOnClickListener(v -> openApp(e, true));
        box.setOnLongClickListener(v -> {
            showAppMenu(e);
            return true;
        });
        return box;
    }

    private void filter(String q) {
        String key = q == null ? "" : q.trim().toLowerCase();

        // 搜索时进入「列表态」：把全部匹配结果放一页；否则按页切分
        List<AppEntry> src = new ArrayList<>();
        for (AppEntry e : all) {
            if (key.isEmpty() || e.label.toLowerCase().contains(key) || e.pkg.contains(key)) {
                src.add(e);
            }
        }

        page.clear();
        if (key.isEmpty()) {
            int from = currentPage * PAGE_SIZE;
            for (int i = from; i < Math.min(src.size(), from + PAGE_SIZE); i++) page.add(src.get(i));
        } else {
            page.addAll(src);
        }
        adapter.notifyDataSetChanged();
        dots.setVisibility(key.isEmpty() ? View.VISIBLE : View.GONE);
        refreshDots();
    }

    private void refreshDots() {
        dots.removeAllViews();
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        for (int i = 0; i < Math.min(pages, 5); i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(6), dp(6));
            lp.leftMargin = dp(3);
            lp.rightMargin = dp(3);
            dot.setLayoutParams(lp);
            dot.setBackgroundResource(i == currentPage
                    ? R.drawable.dot_on : R.drawable.dot_off);
            dots.addView(dot);
        }
    }

    /** 打开应用；sendToIsland=true 时同步把应用送上灵动岛。 */
    private void openApp(AppEntry e, boolean sendToIsland) {
        if (sendToIsland && IslandService.isRunning()) {
            Intent i = new Intent(this, IslandService.class);
            i.setAction(IslandService.ACTION_SHOW_APP);
            i.putExtra(IslandService.EXTRA_PKG, e.pkg);
            i.putExtra(IslandService.EXTRA_LABEL, e.label);
            startService(i);
        }
        try {
            startActivity(e.intent);
        } catch (Exception ex) {
            toast("打不开：" + e.label);
        }
    }

    /** 长按应用：KISS 风格的选项菜单。 */
    private void showAppMenu(AppEntry e) {
        final String[] items = {
                "打开",
                "送上灵动岛",
                "应用信息",
                "卸载"
        };
        new android.app.AlertDialog.Builder(this)
                .setTitle(e.label)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            openApp(e, true);
                            break;
                        case 1:
                            if (!IslandService.isRunning()) {
                                toast("先打开灵动岛");
                                return;
                            }
                            Intent i = new Intent(this, IslandService.class);
                            i.setAction(IslandService.ACTION_SHOW_APP);
                            i.putExtra(IslandService.EXTRA_PKG, e.pkg);
                            i.putExtra(IslandService.EXTRA_LABEL, e.label);
                            startService(i);
                            toast(e.label + " 已上岛");
                            break;
                        case 2:
                            startActivity(new Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:" + e.pkg)));
                            break;
                        case 3:
                            new android.app.AlertDialog.Builder(this)
                                    .setTitle("卸载 " + e.label + "？")
                                    .setPositiveButton("卸载", (dd, ww) -> startActivity(
                                            new Intent(Intent.ACTION_DELETE,
                                                    android.net.Uri.parse("package:" + e.pkg))))
                                    .setNegativeButton("取消", null)
                                    .show();
                            break;
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }


    /** 横滑切页：只拦截横向手势，纵向仍交给 GridView 自己滚。 */
    private void setupSwipe() {
        final float[] down = new float[2];
        grid.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    down[0] = e.getX();
                    down[1] = e.getY();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    float dx = e.getX() - down[0];
                    float dy = e.getY() - down[1];
                    // 阈值调到 72dp 且要求明显的横向意图，减少误切
                    if (Math.abs(dx) > dp(72) && Math.abs(dx) > Math.abs(dy) * 1.8f) {
                        if (dx < 0) goPage(currentPage + 1, -1);
                        else goPage(currentPage - 1, 1);
                    }
                    break;
            }
            return false;   // 交回 GridView，保证纵向滚动与点击正常
        });
    }

    /**
     * 切页，带 iOS 式的「滑出 → 滑入」动画。
     * @param dir -1 表示向左切（下一页），+1 表示向右切（上一页）
     */
    private void goPage(int target, int dir) {
        if (search != null && search.getText().length() > 0) return;  // 搜索态不分页
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (target < 0 || target >= pages) {
            toast(target < 0 ? "已经是第一页" : "已经是最后一页");
            return;
        }
        lastSwipeAt = System.currentTimeMillis();

        final float shift = dp(56) * dir;
        final int next = target;

        // 滑出
        grid.animate()
                .translationX(-shift)
                .alpha(0.25f)
                .setDuration(110)
                .withEndAction(() -> {
                    currentPage = next;
                    filter("");
                    // 从另一侧滑入
                    grid.setTranslationX(shift);
                    grid.setAlpha(0.25f);
                    grid.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(160)
                            .start();
                })
                .start();
    }

    private void toggleIsland() {
        if (!IslandService.isRunning()) {
            if (!IslandService.canDraw(this)) {
                toast("去 vivo 权限管理打开「悬浮窗」");
                return;
            }
            startService(new Intent(this, IslandService.class));
            toast("灵动岛已开启");
        } else {
            stopService(new Intent(this, IslandService.class));
            toast("灵动岛已关闭");
        }
        islandRunning = !islandRunning;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------
    private class AppAdapter extends BaseAdapter {
        public int getCount() {
            return page.size();
        }

        public Object getItem(int i) {
            return page.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) v = getLayoutInflater().inflate(R.layout.item_app, parent, false);

            AppEntry e = page.get(position);
            ImageView iv = v.findViewById(R.id.iv_icon);
            TextView tv = v.findViewById(R.id.tv_label);
            iv.setImageDrawable(e.icon);
            tv.setText(e.label);
            return v;
        }
    }
}
