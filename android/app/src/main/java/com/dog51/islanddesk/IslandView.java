package com.dog51.islanddesk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 灵动岛（iOS 风格）—— 低占用实现要点：
 *
 *  · 不调 setLayerType(SOFTWARE)，全程硬件绘制（老机器少了整屏软件合成）
 *  · 阴影改成描边，避免 software layer 与 setShadowLayer 的离屏绘制
 *  · 时钟只在「分钟变化」或「展开态」时重绘，不做每秒重绘
 *  · 动画用 16ms 步进 + Overshoot，只在展开/收起期间跑，静止时零重绘
 *  · 全部尺寸按 dp 计算，720p 屏也不会溢出
 */
public class IslandView extends View {

    public interface Callback {
        void onLongPress();
    }

    private static final int C_BLACK = 0xFF000000;
    private static final int C_TEXT = 0xFFFFFFFF;
    private static final int C_DIM = 0xFF8E8E93;
    private static final int C_GREEN = 0xFF30D158;
    private static final int C_ORANGE = 0xFFFF9F0A;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;

    private final float wCollapsed, hCollapsed, wExpanded, hExpanded;
    private final int radCollapsed, radExpanded;

    private float prog = 0f;          // 0 收起 / 1 展开
    private float target = 0f;
    private boolean animating;

    private int battery = -1;
    private boolean charging;

    // ---- 应用态：显示当前打开的应用，替代重复的时间/电量 ----
    private android.graphics.drawable.Drawable appIcon;
    private String appLabel;
    private boolean appMode;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final DecelerateInterpolator ease = new DecelerateInterpolator(1.6f);
    private final OvershootInterpolator spring = new OvershootInterpolator(0.85f);

    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat md = new SimpleDateFormat("M月d日 EEEE", Locale.CHINA);
    private String timeStr = "";
    private String dateStr = "";
    private int lastMinute = -1;

    private float downY, downProg;
    private boolean dragging, longPressed, released;
    private long downAt;

    private Callback cb;

    public IslandView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;

        // 720p(360dp 宽) 下留出边距，不会贴边
        wCollapsed = 132 * d;
        hCollapsed = 36 * d;
        wExpanded = 336 * d;
        hExpanded = 172 * d;
        radCollapsed = (int) (18 * d);
        radExpanded = (int) (34 * d);

        tick();
    }

    public void setCallback(Callback c) {
        cb = c;
    }

    public void setBattery(int percent, boolean isCharging) {
        if (percent == battery && isCharging == charging) return;
        battery = percent;
        charging = isCharging;
        invalidate();
    }

    /** 上岛：显示某个应用的图标与名字（替代时间/电量，避免和状态栏重复）。 */
    public void showApp(android.graphics.drawable.Drawable icon, String label) {
        appIcon = icon;
        appLabel = label == null ? "" : label;
        appMode = true;
        if (prog < 0.18f) expand();
        invalidate();
    }

    /** 回到普通模式（时间/电量）。 */
    public void clearApp() {
        appMode = false;
        appIcon = null;
        appLabel = null;
        collapse();
        invalidate();
    }

    /** 收起态高度（dp），服务据此把它垂直居中到状态栏里 */
    public float collapsedHeightDp() {
        return hCollapsed / d;
    }

    public void toggle() {
        to(target > 0.5f ? 0f : 1f);
    }

    public void expand() {
        to(1f);
    }

    public void collapse() {
        to(0f);
    }

    // ------------------------------------------------------------------
    private void to(float t) {
        target = t;
        if (!animating) {
            animating = true;
            h.post(step);
        }
    }

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            float delta = (target - prog) * 0.34f;
            prog += delta;
            boolean settled = Math.abs(target - prog) < 0.004f;
            if (settled) prog = target;

            applySize();
            invalidate();

            if (settled) {
                animating = false;
            } else {
                h.postDelayed(this, 16);
            }
        }
    };

    private void applySize() {
        if (!(getLayoutParams() instanceof android.view.WindowManager.LayoutParams)) return;
        android.view.WindowManager.LayoutParams lp =
                (android.view.WindowManager.LayoutParams) getLayoutParams();
        float t = spring.getInterpolation(Math.min(1f, prog));
        lp.width = (int) (wCollapsed + (wExpanded - wCollapsed) * t);
        lp.height = (int) (hCollapsed + (hExpanded - hCollapsed) * t);
        try {
            ((android.view.WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE))
                    .updateViewLayout(this, lp);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------
    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), hh = getHeight();
        if (w <= 0 || hh <= 0) return;

        float rad = radCollapsed + (radExpanded - radCollapsed) * ease.getInterpolation(Math.min(1f, prog));

        // 底：纯黑圆角，不描边（iOS 的岛就是纯黑）
        r.set(0, 0, w, hh);
        p.setStyle(Paint.Style.FILL);
        p.setColor(C_BLACK);
        canvas.drawRoundRect(r, rad, rad, p);

        if (appMode) {
            if (prog < 0.18f) drawAppPill(canvas, w, hh);
            else drawAppCard(canvas, w, hh);
        } else if (prog < 0.18f) {
            drawPill(canvas, w, hh);
        } else {
            drawCard(canvas, w, hh);
        }
    }

    /** 收起态：左时间 · 右电量（iOS 岛的最小形态） */
    private void drawPill(Canvas canvas, float w, float hh) {
        float cy = hh / 2f;

        // 左侧状态点（充电/低电量变色）
        p.setStyle(Paint.Style.FILL);
        p.setColor(charging ? C_GREEN : (battery >= 0 && battery <= 20 ? C_ORANGE : 0xFF48484A));
        canvas.drawCircle(20 * d, cy, 2.6f * d, p);

        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setColor(C_TEXT);
        p.setTextSize(13 * d);
        p.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(timeStr, 30 * d, cy + 4.6f * d, p);

        if (battery >= 0) {
            p.setTextAlign(Paint.Align.RIGHT);
            p.setTextSize(11.5f * d);
            p.setColor(charging ? C_GREEN : C_DIM);
            canvas.drawText(battery + "%", w - 18 * d, cy + 4 * d, p);
        }
    }

    /** 展开态：大时间 + 日期 + 电量条（iOS 通知/播放态的简化版） */
    private void drawCard(Canvas canvas, float w, float hh) {
        float pad = 24 * d;

        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        p.setColor(C_TEXT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(46 * d);
        canvas.drawText(timeStr, pad, 60 * d, p);

        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(12.5f * d);
        p.setColor(C_DIM);
        canvas.drawText(dateStr, pad, 82 * d, p);

        // 分隔线
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x1FFFFFFF);
        canvas.drawRect(pad, 96 * d, w - pad, 96 * d + 1, p);

        // 电量条
        if (battery >= 0) {
            float y = 118 * d, barW = w - pad * 2, barH = 7 * d;

            r.set(pad, y, w - pad, y + barH);
            p.setColor(0x24FFFFFF);
            canvas.drawRoundRect(r, barH / 2, barH / 2, p);

            float fill = Math.max(0.03f, battery / 100f);
            r.set(pad, y, pad + barW * fill, y + barH);
            p.setColor(charging ? C_GREEN : (battery <= 20 ? C_ORANGE : 0xFF0A84FF));
            canvas.drawRoundRect(r, barH / 2, barH / 2, p);

            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            p.setTextSize(12 * d);
            p.setColor(C_TEXT);
            p.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(battery + "%", pad, y - 8 * d, p);

            p.setColor(charging ? C_GREEN : C_DIM);
            p.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(charging ? "充电中" : "电池", w - pad, y - 8 * d, p);
        }

        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(10.5f * d);
        p.setColor(0x4DFFFFFF);
        canvas.drawText("轻点收起 · 上滑隐藏 · 长按脉冲", w / 2f, hh - 13 * d, p);
    }


    /** 收起态·应用模式：小图标 + 应用名 */
    private void drawAppPill(Canvas canvas, float w, float hh) {
        float cy = hh / 2f;
        float size = 22 * d;

        if (appIcon != null) {
            r.set(14 * d, cy - size / 2f, 14 * d + size, cy + size / 2f);
            appIcon.setBounds((int) r.left, (int) r.top, (int) r.right, (int) r.bottom);
            appIcon.draw(canvas);
        }

        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setColor(C_TEXT);
        p.setTextSize(13 * d);
        p.setTextAlign(Paint.Align.LEFT);

        float tx = 14 * d + size + 10 * d;
        String label = appLabel == null ? "" : appLabel;
        canvas.save();
        canvas.clipRect(tx, 0, w - 12 * d, hh);
        canvas.drawText(label, tx, cy + 4.6f * d, p);
        canvas.restore();

        // 右侧小绿点：表示「已上岛」
        p.setColor(C_GREEN);
        canvas.drawCircle(w - 14 * d, cy, 2.4f * d, p);
    }

    /** 展开态·应用模式：大图标 + 应用名 + 电量条 */
    private void drawAppCard(Canvas canvas, float w, float hh) {
        float pad = 24 * d;
        float size = 56 * d;

        if (appIcon != null) {
            r.set(pad, 26 * d, pad + size, 26 * d + size);
            appIcon.setBounds((int) r.left, (int) r.top, (int) r.right, (int) r.bottom);
            appIcon.draw(canvas);
        }

        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setColor(C_TEXT);
        p.setTextSize(20 * d);
        p.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(appLabel == null ? "" : appLabel, pad + size + 16 * d, 52 * d, p);

        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(12 * d);
        p.setColor(C_DIM);
        canvas.drawText("正在使用", pad + size + 16 * d, 72 * d, p);

        // 电量条（这里保留，展开态看得到才有意义）
        if (battery >= 0) {
            float y = 112 * d, barW = w - pad * 2, barH = 7 * d;
            r.set(pad, y, w - pad, y + barH);
            p.setColor(0x24FFFFFF);
            canvas.drawRoundRect(r, barH / 2, barH / 2, p);

            float fill = Math.max(0.03f, battery / 100f);
            r.set(pad, y, pad + barW * fill, y + barH);
            p.setColor(charging ? C_GREEN : (battery <= 20 ? C_ORANGE : 0xFF0A84FF));
            canvas.drawRoundRect(r, barH / 2, barH / 2, p);

            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            p.setTextSize(11.5f * d);
            p.setColor(C_TEXT);
            p.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(battery + "%", pad, y - 8 * d, p);

            p.setColor(C_DIM);
            p.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(charging ? "充电中" : "电池", w - pad, y - 8 * d, p);
        }

        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(10.5f * d);
        p.setColor(0x4DFFFFFF);
        canvas.drawText("轻点收起", w / 2f, hh - 13 * d, p);
    }

    // ------------------------------------------------------------------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                downProg = prog;
                downAt = System.currentTimeMillis();
                dragging = false;
                longPressed = false;
                h.postDelayed(longPress, 500);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (Math.abs(e.getRawY() - downY) > 7 * d) {
                    dragging = true;
                    h.removeCallbacks(longPress);
                    animating = false;
                    h.removeCallbacks(step);

                    float delta = (e.getRawY() - downY) / (70 * d);
                    prog = clamp(downProg + delta);
                    target = prog;
                    applySize();
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                h.removeCallbacks(longPress);
                long dur = System.currentTimeMillis() - downAt;

                if (!dragging && !longPressed && dur < 380) {
                    toggle();
                } else if (dragging) {
                    // 上滑超过 30% 视为收起
                    to(prog > 0.35f ? 1f : 0f);
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            longPressed = true;
            if (cb != null) cb.onLongPress();
        }
    };

    // ------------------------------------------------------------------
    /** 每秒一次，但只在分钟变化或展开态时才真正重绘 */
    private void tick() {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                int minute = (int) (now / 60000);
                if (minute != lastMinute) {
                    lastMinute = minute;
                    Date at = new Date(now);
                    timeStr = hm.format(at);
                    dateStr = md.format(at);
                    if (prog < 0.18f) invalidate();
                }
                if (prog >= 0.18f) invalidate();
                h.postDelayed(this, 1000);
            }
        }, 1000);
    }

    public void stopTicker() {
        h.removeCallbacksAndMessages(null);
    }
}
