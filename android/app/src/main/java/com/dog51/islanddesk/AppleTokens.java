package com.dog51.islanddesk;

/**
 * Apple HIG 的设计令牌（Dark Mode 取值）。
 *
 * 来源：Apple Human Interface Guidelines —— 系统颜色 / 字体大小 / 圆角 / 间距。
 * 把这些写死成常量，避免各处魔法数字漂移。
 */
final class AppleTokens {

    private AppleTokens() {
    }

    // ---- 系统色（iOS Dark） ------------------------------------------
    static final int SYSTEM_BLUE = 0xFF0A84FF;
    static final int SYSTEM_GREEN = 0xFF30D158;
    static final int SYSTEM_ORANGE = 0xFFFF9F0A;
    static final int SYSTEM_RED = 0xFFFF453A;
    static final int SYSTEM_PINK = 0xFFFF375F;

    static final int LABEL = 0xFFFFFFFF;
    static final int SECONDARY_LABEL = 0x99EBEBF5;   // 60%
    static final int TERTIARY_LABEL = 0x4DEBEBF5;    // 30%
    static final int QUATERNARY_LABEL = 0x33EBEBF5;  // 18%

    static final int SEPARATOR = 0x99545458;
    static final int OPAQUE_SEPARATOR = 0xFF38383A;

    // ---- 背景（Dark Mode 层级） --------------------------------------
    static final int SYSTEM_BACKGROUND = 0xFF000000;
    static final int SECONDARY_BACKGROUND = 0xFF1C1C1E;
    static final int TERTIARY_BACKGROUND = 0xFF2C2C2E;
    static final int GROUPED_BACKGROUND = 0xFF000000;
    static final int GROUPED_SECONDARY = 0xFF1C1C1E;

    // ---- 字体（SF 对应 Android 的 sans-serif 家族） -------------------
    static final String FONT_REGULAR = "sans-serif";
    static final String FONT_MEDIUM = "sans-serif-medium";
    static final String FONT_THIN = "sans-serif-thin";
    static final String FONT_LIGHT = "sans-serif-light";

    /** HIG 字阶（单位 sp） */
    static final float LARGE_TITLE = 34f;
    static final float TITLE1 = 28f;
    static final float TITLE2 = 22f;
    static final float TITLE3 = 20f;
    static final float HEADLINE = 17f;   // semibold
    static final float BODY = 17f;
    static final float CALLOUT = 16f;
    static final float SUBHEAD = 15f;
    static final float FOOTNOTE = 13f;
    static final float CAPTION1 = 12f;
    static final float CAPTION2 = 11f;

    // ---- 圆角 ---------------------------------------------------------
    static final int RADIUS_SMALL = 8;
    static final int RADIUS_FIELD = 10;
    static final int RADIUS_CARD = 13;
    static final int RADIUS_SHEET = 20;
    static final int RADIUS_ISLAND = 34;

    // ---- 间距（8pt 网格） ---------------------------------------------
    static final int S1 = 4;
    static final int S2 = 8;
    static final int S3 = 12;
    static final int S4 = 16;
    static final int S5 = 20;
    static final int S6 = 24;
    static final int S8 = 32;
}
