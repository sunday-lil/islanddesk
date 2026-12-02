package com.dog51.islanddesk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 灵动岛本体：一个自绘 View，靠 WindowManager 浮在状态栏下面。
 *
 * 形态：
 *   收起 = 黑色小胶囊（带时间 / 电量 / 一个指示点）
 *   展开 = 大号圆角卡片（时间、日期、电量、状态）
 *
 * 交互：
 *   点击      展开 / 收起
 *   向下拖     展开
 *   向上拖     收起
 *   长按      切换「充电脉冲」演示
 */
public class IslandView extends View {

    public interface Callback {
        void onLongPress();
    }

    private static final int COLOR_PILL = 0xFF000000;
    private static final int COLOR_CARD = 0xFF0D0D0F;
    private static final int COLOR_TEXT = 0xFFF2F2F7;
    private static final int COLOR_SUB = 0xFF8E8E93;
    private static final int COLOR_ACCENT = 0xFF34C759;   // 电量正常
    private static final int COLOR_WARN = 0xFFFF9F0A;     // 低电量
    private static final int COLOR_CHARGE = 0xFF30D158;   // 充电

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;

    private float progress = 0f;           // 0 = 收起, 1 = 展开
    private float targetProgress = 0f;

    private int batteryPercent = -1;
    private boolean charging = false;
    private boolean demoPulse = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean clockRunning;

    private final float collapsedW, collapsedH, expandedW, expandedH;
    private final int collapsedR, expandedR;

    private float downY;
    private float downProgress;
    private boolean dragging;
    private long downTime;
    private boolean longPressed;

    private Callback callback;

    public IslandView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        collapsedW = 112 * density;
        collapsedH = 30 * density;
        expandedW = 300 * density;
        expandedH = 148 * density;
        collapsedR = (int) (16 * density);
        expandedR = (int) (26 * density);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setCallback(Callback cb) {
        this.callback = cb;
    }

    // ------------------------------------------------------------------
    public void setBattery(int percent, boolean isCharging) {
        this.batteryPercent = percent;
        this.charging = isCharging;
        invalidate();
    }

    public void toggle() {
        animateTo(targetProgress > 0.5f ? 0f : 1f);
    }

    public void expand() {
        animateTo(1f);
    }

    public void collapse() {
        animateTo(0f);
    }

    private void animateTo(float to) {
        targetProgress = to;
        handler.removeCallbacks(animStep);
        handler.post(animStep);
    }

    private final Runnable animStep = new Runnable() {
        @Override
        public void run() {
            float diff = targetProgress - progress;
            if (Math.abs(diff) < 0.01f) {
                progress = targetProgress;
                updateLayoutParams();
                invalidate();
                return;
            }
            progress += diff * 0.28f;
            updateLayoutParams();
            invalidate();
            handler.postDelayed(this, 16);
        }
    };

    private void updateLayoutParams() {
        android.view.ViewGroup.LayoutParams base = getLayoutParams();
        if (base instanceof android.view.WindowManager.LayoutParams) {
            android.view.WindowManager.LayoutParams lp =
                    (android.view.WindowManager.LayoutParams) base;
            lp.width = (int) lerp(collapsedW, expandedW, progress);
            lp.height = (int) lerp(collapsedH, expandedH, progress);
            try {
                ((android.view.WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE))
                        .updateViewLayout(this, lp);
            } catch (Exception ignored) {
            }
        }
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * new DecelerateInterpolator().getInterpolation(t);
    }

    // ------------------------------------------------------------------
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float r = lerp(collapsedR, expandedR, progress);

        rect.set(0, 0, w, h);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(progress < 0.5f ? COLOR_PILL : COLOR_CARD);
        paint.setShadowLayer(progress > 0.05f ? 12 * density : 6 * density, 0, 3 * density, 0x66000000);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.clearShadowLayer();

        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());

        if (progress < 0.22f) {
            drawCollapsed(canvas, w, h, time);
        } else {
            drawExpanded(canvas, w, h, time);
        }
    }

    /** 收起态：左边一个点 + 时间，右边电量 */
    private void drawCollapsed(Canvas canvas, float w, float h, String time) {
        float cy = h / 2f;

        // 状态点
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(charging || demoPulse ? COLOR_CHARGE : (batteryPercent >= 0 && batteryPercent <= 20 ? COLOR_WARN : COLOR_ACCENT));
        canvas.drawCircle(18 * density, cy, 3.6f * density, paint);

        // 时间
        paint.setColor(COLOR_TEXT);
        paint.setTextSize(12.5f * density);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(time, 26 * density, cy + 4.4f * density, paint);

        // 电量
        if (batteryPercent >= 0) {
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setColor(CHARGE_OR_SUB());
            paint.setTextSize(11 * density);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            canvas.drawText(batteryPercent + "%", w - 12 * density, cy + 4 * density, paint);
        }
    }

    private int CHARGE_OR_SUB() {
        return charging ? COLOR_CHARGE : COLOR_SUB;
    }

    /** 展开态：大卡片 */
    private void drawExpanded(Canvas canvas, float w, float h, String time) {
        float pad = 22 * density;

        // 时间（大）
        paint.setColor(COLOR_TEXT);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        paint.setTextSize(34 * density);
        canvas.drawText(time, pad, 46 * density, paint);

        // 日期
        String date = new SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(new Date());
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(12 * density);
        paint.setColor(COLOR_SUB);
        canvas.drawText(date, pad, 66 * density, paint);

        // 分隔线
        paint.setStrokeWidth(1);
        paint.setColor(0x1FFFFFFF);
        canvas.drawLine(pad, 80 * density, w - pad, 80 * density, paint);

        // 电量条
        if (batteryPercent >= 0) {
            float barY = 100 * density;
            float barW = w - pad * 2;
            float barH = 6 * density;
            rect.set(pad, barY, w - pad, barY + barH);
            paint.setColor(0x22FFFFFF);
            canvas.drawRoundRect(rect, barH / 2, barH / 2, paint);

            rect.set(pad, barY, pad + barW * (batteryPercent / 100f), barY + barH);
            paint.setColor(charging ? COLOR_CHARGE : (batteryPercent <= 20 ? COLOR_WARN : COLOR_ACCENT));
            canvas.drawRoundRect(rect, barH / 2, barH / 2, paint);

            paint.setColor(COLOR_TEXT);
            paint.setTextSize(12 * density);
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(batteryPercent + "%", pad, barY - 7 * density, paint);

            paint.setColor(charging ? COLOR_CHARGE : COLOR_SUB);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(charging ? "充电中" : "电池", w - pad, barY - 7 * density, paint);
        }

        // 底部提示
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(11 * density);
        paint.setColor(0x66FFFFFF);
        canvas.drawText("点一下收起 · 长按切换脉冲", w / 2f, h - 14 * density, paint);
    }

    // ------------------------------------------------------------------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                downProgress = progress;
                downTime = System.currentTimeMillis();
                dragging = false;
                longPressed = false;
                handler.postDelayed(longPressCheck, 520);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getRawY() - downY) > 8 * density) {
                    dragging = true;
                    handler.removeCallbacks(longPressCheck);
                    targetProgress = clamp(downProgress + (e.getRawY() - downY) / (60 * density));
                    progress = targetProgress;
                    updateLayoutParams();
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPressCheck);
                if (!dragging && !longPressed && System.currentTimeMillis() - downTime < 400) {
                    toggle();
                } else if (dragging) {
                    animateTo(progress > 0.5f ? 1f : 0f);
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private final Runnable longPressCheck = new Runnable() {
        @Override
        public void run() {
            longPressed = true;
            demoPulse = !demoPulse;
            invalidate();
            if (callback != null) callback.onLongPress();
        }
    };

    // ------------------------------------------------------------------
    public void startClock() {
        clockRunning = true;
        handler.post(clockTick);
    }

    public void stopClock() {
        clockRunning = false;
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(animStep);
        handler.removeCallbacks(longPressCheck);
    }

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (!clockRunning) return;
            if (progress > 0.05f) invalidate();
            handler.postDelayed(this, 1000);
        }
    };
}
