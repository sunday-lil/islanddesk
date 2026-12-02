package com.dog51.islanddesk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 自绘状态栏：左侧时间、右侧电量，中间留给灵动岛。
 *
 * 为什么要自己画？
 *   Android 7.1 的 SystemUI 不能改（无 root），但状态栏这块区域是
 *   TYPE_PHONE 悬浮窗能盖住的。盖住之后由我们自己渲染同样的信息，
 *   就得到"状态栏 + 灵动岛"浑然一体的效果，也不会和系统图标重复。
 *
 * 低占用：只在分钟变化 / 电量变化时重绘，静止时零绘制。
 */
public class StatusBarView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final float barH;

    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private String timeStr = "";
    private int lastMinute = -1;

    private int battery = -1;
    private boolean charging;

    private final Handler h = new Handler(Looper.getMainLooper());

    public StatusBarView(Context c, int barHeightPx) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        barH = barHeightPx;
        setBackgroundColor(0xFF000000);
        startTicker();
    }

    public void setBattery(int percent, boolean isCharging) {
        if (percent == battery && isCharging == charging) return;
        battery = percent;
        charging = isCharging;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        if (w <= 0) return;
        float cy = getHeight() / 2f;

        // 左侧时间：iOS 状态栏的字重与字号
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(13 * d);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(timeStr, 16 * d, cy + 4.6f * d, p);

        // 右侧：电量数字 + 小电池图形
        if (battery >= 0) {
            String pct = battery + "%";
            p.setTextSize(12 * d);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(charging ? 0xFF30D158 : 0xFFFFFFFF);
            canvas.drawText(pct, w - 40 * d, cy + 4f * d, p);

            // 电池外壳
            float bw = 20 * d, bh = 10 * d;
            float left = w - 34 * d, top = cy - bh / 2f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(0x99FFFFFF);
            canvas.drawRoundRect(left, top, left + bw, top + bh, 2.5f * d, 2.5f * d, p);

            // 电池正极
            p.setStyle(Paint.Style.FILL);
            canvas.drawRect(left + bw + 1 * d, cy - 2.5f * d, left + bw + 3 * d, cy + 2.5f * d, p);

            // 电量填充
            float fillW = (bw - 3 * d) * Math.max(0.05f, battery / 100f);
            p.setColor(charging ? 0xFF30D158 : (battery <= 20 ? 0xFFFF9F0A : 0xFFFFFFFF));
            canvas.drawRect(left + 1.5f * d, top + 1.5f * d, left + 1.5f * d + fillW, top + bh - 1.5f * d, p);
        }
    }

    private void startTicker() {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                int minute = (int) (now / 60000);
                if (minute != lastMinute) {
                    lastMinute = minute;
                    timeStr = hm.format(new Date(now));
                    invalidate();
                }
                h.postDelayed(this, 1000);
            }
        }, 200);
    }

    public void stopTicker() {
        h.removeCallbacksAndMessages(null);
    }

    public float barHeightDp() {
        return barH / d;
    }
}
