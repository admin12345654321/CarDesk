package com.seanlan.cardesk;

import android.graphics.drawable.Drawable;

/** 一個可啟動的 App */
public class AppInfo {
    public String pkg;
    public String cls;
    public String label;
    public Drawable icon;

    public String key() {
        return pkg + "|" + cls;
    }
}
