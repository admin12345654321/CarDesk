package com.seanlan.cardesk;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 一個大按鍵：圖示 + 名稱，支援按壓縮放動畫 */
public class Tile extends LinearLayout {

    public ImageView icon;
    public TextView label;
    public AppInfo app;
    public int slot = -1;      // 桌面格子索引
    public int dockSlot = -1;  // 底部欄索引
    public String customTag;   // 例如 "drawer"

    public Tile(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);
        setBackground(Ui.ripple(c, Ui.CARD, Ui.dp(c, 1), Ui.CARD_LINE, Ui.dp(c, 14)));

        icon = new ImageView(c);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(icon);

        label = new TextView(c);
        label.setTextColor(Ui.TEXT);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        addView(label);
    }

    public void setApp(AppInfo a) {
        app = a;
        customTag = null;
        if (a == null) {
            setEmpty(true);
            return;
        }
        icon.setImageDrawable(a.icon);
        label.setText(a.label);
        label.setTextColor(Ui.TEXT);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, lastTextSize > 0 ? lastTextSize : Ui.dp(getContext(), 12));
    }

    public void setCustom(Drawable d, String text, String tag) {
        app = null;
        customTag = tag;
        icon.setImageDrawable(d);
        label.setText(text);
        label.setTextColor(Ui.TEXT);
    }

    public void setEmpty(boolean empty) {
        if (empty) {
            app = null;
            customTag = null;
            icon.setImageDrawable(new PlusDrawable(Ui.alpha(Ui.DIM, 140)));
            label.setText("加入 App");
            label.setTextColor(Ui.DIM);
        }
    }

    private float lastTextSize;

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getSize(hSpec);
        if (w <= 0 || h <= 0) {
            super.onMeasure(wSpec, hSpec);
            return;
        }
        int min = Math.min(w, h);
        int side = (int) (min * 0.52f);
        int padX = Ui.dp(getContext(), 6);
        setPadding(padX, (int) (min * 0.07f), padX, Ui.dp(getContext(), 4));

        icon.measure(MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY));

        lastTextSize = Math.max(Ui.dp(getContext(), 9), min * 0.125f);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, lastTextSize);
        label.measure(MeasureSpec.makeMeasureSpec(Math.max(1, w - padX * 2), MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST));

        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        int side = icon.getMeasuredWidth();
        int lh = label.getMeasuredHeight();
        int gap = Ui.dp(getContext(), 3);
        int content = side + gap + lh;
        int top = Math.max(getPaddingTop(), (h - content) / 2);

        int ix = (w - side) / 2;
        icon.layout(ix, top, ix + side, top + side);

        int ly = top + side + gap;
        int lw = Math.min(label.getMeasuredWidth(), w - getPaddingLeft() - getPaddingRight());
        label.layout((w - lw) / 2, ly, (w + lw) / 2, ly + lh);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                break;
        }
        return super.onTouchEvent(e);
    }

    /** 空心圓角「＋」 */
    public static class PlusDrawable extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public PlusDrawable(int color) {
            p.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            RectF b = new RectF(getBounds());
            float s = b.width();
            float th = s * 0.085f;
            float r = th / 2f;
            float c = s / 2f;
            float half = s * 0.30f;
            RectF h1 = new RectF(c - half, c - th / 2f, c + half, c + th / 2f);
            RectF v1 = new RectF(c - th / 2f, c - half, c + th / 2f, c + half);
            canvas.drawRoundRect(h1, r, r, p);
            canvas.drawRoundRect(v1, r, r, p);
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** 3×3 圓點：代表「全部應用」 */
    public static class DotsDrawable extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public DotsDrawable(int color) {
            p.setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            RectF b = new RectF(getBounds());
            float s = b.width();
            float d = s * 0.16f;
            float gap = s * 0.30f;
            float start = s / 2f - gap;
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    float cx = b.left + start + c * gap;
                    float cy = b.top + start + r * gap;
                    canvas.drawCircle(cx, cy, d / 2f, p);
                }
            }
        }

        @Override public void setAlpha(int a) { p.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
