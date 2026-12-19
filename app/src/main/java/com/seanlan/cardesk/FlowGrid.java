package com.seanlan.cardesk;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** 依可用寬度自動決定欄數的方格容器（等寬等高、自動換行） */
public class FlowGrid extends ViewGroup {

    private final int gap;
    private int minCell;
    private int columns = 0;   // >0 時固定欄數
    private int cols = 1;
    private int cellW, cellH;

    public FlowGrid(Context c, int gapDp, int minCellDp) {
        super(c);
        gap = Ui.dp(c, gapDp);
        minCell = Ui.dp(c, minCellDp);
    }

    public void setMinCell(int dp) {
        minCell = Ui.dp(getContext(), dp);
    }

    public void setColumns(int n) {
        columns = n;
    }

    public int getColumns() {
        return cols;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (w <= 0) w = Ui.dp(getContext(), 320);
        int n = columns > 0 ? columns : Math.max(2, (int) Math.floor((w + gap) / (float) (minCell + gap)));
        cols = n;
        cellW = (w - gap * (n - 1)) / n;
        cellH = cellW;
        int count = getChildCount();
        int rows = count == 0 ? 0 : (count + n - 1) / n;
        for (int i = 0; i < count; i++) {
            View ch = getChildAt(i);
            ch.measure(MeasureSpec.makeMeasureSpec(cellW, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(cellH, MeasureSpec.EXACTLY));
        }
        int height = rows == 0 ? 0 : rows * cellH + (rows - 1) * gap;
        int mode = MeasureSpec.getMode(hSpec);
        if (mode == MeasureSpec.EXACTLY) {
            setMeasuredDimension(w, MeasureSpec.getSize(hSpec));
        } else {
            setMeasuredDimension(w, height);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            int row = i / cols;
            int col = i % cols;
            int x = col * (cellW + gap);
            int y = row * (cellH + gap);
            View ch = getChildAt(i);
            ch.layout(x, y, x + cellW, y + cellH);
        }
    }
}
