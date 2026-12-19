package com.seanlan.cardesk;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** 全螢幕浮層對話框，用於「選擇 App」「全部應用」「設定」 */
public class Overlay extends Dialog {

    private final float dim;

    public Overlay(Context c, View box, float dim, boolean full) {
        super(c);
        this.dim = dim;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (getWindow() != null) getWindow().setBackgroundDrawable(new ColorDrawable(0));
        FrameLayout wrap = new FrameLayout(c);
        int pad = Ui.dp(c, 16);
        wrap.setPadding(pad, pad, pad, pad);
        wrap.addView(box, new FrameLayout.LayoutParams(-1, full ? -1 : ViewGroup.LayoutParams.WRAP_CONTENT, full ? android.view.Gravity.TOP : android.view.Gravity.CENTER_VERTICAL));
        setContentView(wrap, new ViewGroup.LayoutParams(-1, -1));
    }

    @Override
    public void show() {
        super.show();
        Window w = getWindow();
        if (w == null) return;
        w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = dim;
        w.setAttributes(lp);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                w.getDecorView();
                w.setDecorFitsSystemWindows(false);
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } else {
                w.getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        } catch (Throwable t) {
            // 部分車機 ROM 的 Window 實作不完整，忽略
        }
    }
}

