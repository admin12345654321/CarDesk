package com.seanlan.cardesk;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;

/** 統一的主題色與繪圖工具 */
public class Ui {

    /** 強調色，可在設定中更換 */
    public static int ACCENT = 0xFFE7B15A;

    public static final int BG_TOP = 0xFF070A0F;
    public static final int BG_BOT = 0xFF141A24;
    public static final int TEXT = 0xFFF3F5F9;
    public static final int DIM = 0xFF97A2B4;
    public static final int CARD = 0x17FFFFFF;
    public static final int CARD_LINE = 0x28FFFFFF;

    public static final int[] ACCENTS = {
            0xFFE7B15A, 0xFF57C8F2, 0xFF5FD98B, 0xFFFF6B6B, 0xFFB48CFF, 0xFF4C8DFF,
            0xFFFF9F45, 0xFFF58FB4, 0xFFD6E85B, 0xFF35D0B0, 0xFFF2F4F7, 0xFFE8B4A0};
    public static final String[] ACCENT_NAMES = {
            "沙金", "冰青", "螢光綠", "賽車紅", "電紫", "極光藍",
            "琥珀橙", "櫻花粉", "青檸", "松石綠", "鈦白", "玫瑰金"};

    /** 由色相（0~360）產生強調色，供自訂色使用 */
    public static int hue(int deg) {
        return Color.HSVToColor(new float[]{((deg % 360) + 360) % 360, 0.55f, 0.95f});
    }

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int alpha(int color, int a) {
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** 由強調色往白色混合，讓數字更亮一點 */
    public static int lighten(int color, float f) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        r = (int) (r + (255 - r) * f);
        g = (int) (g + (255 - g) * f);
        b = (int) (b + (255 - b) * f);
        return Color.rgb(r, g, b);
    }

    public static GradientDrawable card(int fill, int strokeW, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeW > 0) d.setStroke(strokeW, stroke);
        return d;
    }

    public static RippleDrawable ripple(Context c, int fill, int strokeW, int stroke, float radius) {
        GradientDrawable bg = card(fill, strokeW, stroke, radius);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radius);
        return new RippleDrawable(ColorStateList.valueOf(alpha(ACCENT, 0x33)), bg, mask);
    }

    public static LinearGradient vert(int top, int bottom, int h) {
        if (h <= 0) h = 1;
        return new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP);
    }
}
