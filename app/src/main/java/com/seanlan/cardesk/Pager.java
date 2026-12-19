package com.seanlan.cardesk;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

/** 可左右滑動翻頁的容器，放手後自動吸附到整頁 */
public class Pager extends HorizontalScrollView {

    public interface OnPageChanged {
        void onPage(int index, int total);
    }

    private final LinearLayout bar;
    private final List<View> pages = new ArrayList<View>();
    private int index = 0;
    private int pageWidth = 0;
    private OnPageChanged listener;

    private long downTime = 0;

    public Pager(Context c) {
        super(c);
        setHorizontalScrollBarEnabled(false);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        addView(bar, new ViewGroup.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnPageChanged(OnPageChanged l) {
        listener = l;
    }

    public void clear() {
        bar.removeAllViews();
        pages.clear();
        index = 0;
        scrollTo(0, 0);
    }

    public void addPage(View p) {
        pages.add(p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                pageWidth > 0 ? pageWidth : LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
        bar.addView(p, lp);
    }

    public void setPageWidth(int w) {
        pageWidth = w;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View v = bar.getChildAt(i);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null) {
                lp.width = w;
                v.setLayoutParams(lp);
            }
        }
        scrollTo(index * w, 0);
    }

    public int pageIndex() {
        return index;
    }

    public int pageCount() {
        return pages.size();
    }

    public void goPage(int i) {
        if (pages.isEmpty()) return;
        index = Math.max(0, Math.min(pages.size() - 1, i));
        smoothScrollTo(index * getWidth(), 0);
        notifyPage();
    }

    private void notifyPage() {
        if (listener != null) listener.onPage(index, pages.size());
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (w > 0 && w != pageWidth && bar.getChildCount() > 0) {
            pageWidth = w;
            for (int i = 0; i < bar.getChildCount(); i++) {
                View v = bar.getChildAt(i);
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp != null) {
                    lp.width = w;
                    v.setLayoutParams(lp);
                }
            }
        }
        super.onMeasure(wSpec, hSpec);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) downTime = System.currentTimeMillis();
        boolean handled = super.onTouchEvent(e);

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            int w = getWidth();
            if (w > 0 && pages.size() > 1) {
                int base = index * w;
                int dx = getScrollX() - base;
                long dt = Math.max(1, System.currentTimeMillis() - downTime);
                float speed = Math.abs(dx) / (float) dt;
                int target = index;
                // 往左拖（dx>0）＝下一頁；往右拖（dx<0）＝上一頁
                if (dx > w * 0.22f || (speed > 0.9f && dx > Ui.dp(getContext(), 24))) target = index + 1;
                else if (dx < -w * 0.22f || (speed > 0.9f && dx < -Ui.dp(getContext(), 24))) target = index - 1;
                target = Math.max(0, Math.min(pages.size() - 1, target));
                index = target;
                smoothScrollTo(target * w, 0);
                notifyPage();
            }
            return true;
        }
        return handled;
    }
}
