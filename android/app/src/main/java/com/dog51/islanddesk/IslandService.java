package com.dog51.islanddesk;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;

/**
 * 悬浮窗宿主：把 IslandView 挂到状态栏下面。
 *
 * Android 7.1 用 TYPE_PHONE；8.0+ 换成 TYPE_APPLICATION_OVERLAY。
 */
public class IslandService extends Service {

    private static final String TAG = "DynamicIsland";
    private static final String CHANNEL = "island";
    private static final int NOTIFY_ID = 1001;

    /** 供桌面判断当前是否在跑 */
    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    private WindowManager wm;
    private IslandView view;
    private WindowManager.LayoutParams lp;
    private BroadcastReceiver batteryReceiver;

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        view = new IslandView(this);
        view.setCallback(() -> Log.i(TAG, "长按切换脉冲"));

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        float d = getResources().getDisplayMetrics().density;
        lp = new WindowManager.LayoutParams(
                (int) (132 * d), (int) (36 * d),
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        // 放在状态栏下方（不侵入状态栏，避免和系统图标打架）
        lp.y = statusBarHeight() + (int) (2 * d);

        try {
            wm.addView(view, lp);
        } catch (Exception e) {
            Log.e(TAG, "添加悬浮窗失败", e);
            stopSelf();
            return;
        }

        running = true;
        registerBattery();
        startForegroundCompat();
    }

    /** 状态栏高度（px）。没有刘海屏 API 的 Android 7.1 只能这样拿。 */
    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            int h = getResources().getDimensionPixelSize(id);
            if (h > 0) return h;
        }
        return (int) (24 * getResources().getDisplayMetrics().density);
    }

    private void registerBattery() {
        batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                int level = intent.getIntExtra("level", -1);
                int scale = intent.getIntExtra("scale", 100);
                int status = intent.getIntExtra("status", -1);
                int percent = (scale > 0 && level >= 0) ? (int) (level * 100f / scale) : -1;
                boolean charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                        || status == android.os.BatteryManager.BATTERY_STATUS_FULL;
                if (view != null) view.setBattery(percent, charging);
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(batteryReceiver, f);
    }

    private void startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "灵动岛", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setContentTitle("灵动岛")
                .setContentText("轻点展开 · 长按脉冲")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setOngoing(true);
        startForeground(NOTIFY_ID, b.build());
    }

    static final String ACTION_SHOW_APP = "com.dog51.islanddesk.SHOW_APP";
    static final String ACTION_CLEAR_APP = "com.dog51.islanddesk.CLEAR_APP";
    static final String EXTRA_PKG = "pkg";
    static final String EXTRA_LABEL = "label";

    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable revert;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && view != null) {
            String action = intent.getAction();
            if ("EXPAND".equals(action)) {
                view.expand();
            } else if (ACTION_SHOW_APP.equals(action)) {
                String pkg = intent.getStringExtra(EXTRA_PKG);
                String label = intent.getStringExtra(EXTRA_LABEL);
                showApp(pkg, label);
            } else if (ACTION_CLEAR_APP.equals(action)) {
                view.clearApp();
            }
        }
        return START_STICKY;
    }

    /** 把某个应用「送上岛」：显示图标 + 名称，8 秒后自动回落。 */
    private void showApp(String pkg, String label) {
        try {
            android.graphics.drawable.Drawable icon = null;
            if (pkg != null) {
                icon = getPackageManager().getApplicationIcon(pkg);
            }
            view.showApp(icon, label);
            if (revert != null) ui.removeCallbacks(revert);
            revert = () -> {
                if (view != null) view.clearApp();
            };
            ui.postDelayed(revert, 8000);
        } catch (Exception e) {
            Log.w(TAG, "showApp 失败", e);
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            if (batteryReceiver != null) unregisterReceiver(batteryReceiver);
        } catch (Exception ignored) {
        }
        try {
            if (view != null) {
                view.stopTicker();
                wm.removeView(view);
            }
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** 检查悬浮窗权限（没权限时 Android 会静默失败） */
    public static boolean canDraw(Context ctx) {
        if (Build.VERSION.SDK_INT >= 23) {
            return Settings.canDrawOverlays(ctx);
        }
        return true;
    }
}
