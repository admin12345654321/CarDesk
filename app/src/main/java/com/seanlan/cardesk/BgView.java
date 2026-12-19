package com.seanlan.cardesk;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** 深色金屬質感背景（繪製一次後快取） */
public class BgView extends View {

    private Bitmap cache;
    private final Paint paint = new Paint();

    public BgView(Context c) {
        super(c);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        cache = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cache == null || cache.getWidth() != getWidth() || cache.getHeight() != getHeight()) {
            cache = render(getWidth(), getHeight());
        }
        if (cache != null) canvas.drawBitmap(cache, 0, 0, paint);
    }

    private Bitmap render(int w, int h) {
        if (w <= 0 || h <= 0) return null;
        Bitmap bmp;
        try {
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (Throwable t) {
            return null;
        }
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        p.setShader(new LinearGradient(0, 0, w * 0.45f, h, Ui.BG_TOP, Ui.BG_BOT, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        int accent = Ui.ACCENT;
        p.setShader(new RadialGradient(w * 0.12f, -h * 0.05f, Math.max(w, h) * 0.72f,
                new int[]{Ui.alpha(accent, 46), Ui.alpha(accent, 0)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.92f, h * 1.08f, Math.max(w, h) * 0.62f,
                new int[]{0x1A66CCFF, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        // 細微拉絲
        p.setShader(null);
        p.setStrokeWidth(1f);
        Random r = new Random(20);
        for (int i = 0; i < 90; i++) {
            int y = (int) (r.nextFloat() * h);
            int a = 3 + r.nextInt(6);
            p.setColor((a << 24) | 0xFFFFFF);
            c.drawLine(0, y, w, y + (r.nextInt(3) - 1), p);
        }

        // 底部暗角
        p.setShader(new LinearGradient(0, h * 0.55f, 0, h, 0x00000000, 0x73000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        return bmp;
    }
}
