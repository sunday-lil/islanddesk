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
                (int) (112 * d), (int) (32 * d),
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        // 放在状态栏下面，避免压住系统的时间/电量图标
        lp.y = statusBarHeight() + (int) (4 * d);

        try {
            wm.addView(view, lp);
            view.startClock();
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
                .setContentText("悬浮在状态栏下方")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setOngoing(true);
        startForeground(NOTIFY_ID, b.build());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "EXPAND".equals(intent.getAction()) && view != null) {
            view.expand();
        }
        return START_STICKY;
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
                view.stopClock();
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
