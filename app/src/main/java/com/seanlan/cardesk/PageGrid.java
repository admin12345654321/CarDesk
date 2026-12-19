package com.seanlan.cardesk;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** 固定欄×列、平均填滿可用空間的一頁格子 */
public class PageGrid extends ViewGroup {

    private final int cols, rows, gap;

    public PageGrid(Context c, int cols, int rows, int gapDp) {
        super(c);
        this.cols = Math.max(1, cols);
        this.rows = Math.max(1, rows);
        this.gap = Ui.dp(c, gapDp);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getSize(hSpec);
        int cw = (w - gap * (cols - 1)) / cols;
        int chh = (h - gap * (rows - 1)) / rows;
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            getChildAt(i).measure(
                    MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(chh, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        int cw = (w - gap * (cols - 1)) / cols;
        int chh = (h - gap * (rows - 1)) / rows;
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            int row = i / cols;
            int col = i % cols;
            int x = col * (cw + gap);
            int y = row * (chh + gap);
            getChildAt(i).layout(x, y, x + cw, y + chh);
        }
    }
}
