package com.seanlan.cardesk;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 已安裝 App 的清單與快取 */
public class AppRepo {

    /** 桌面格子總數（超過會自動分頁） */
    public static final int SLOTS = 18;

    private static List<AppInfo> cache;

    public static void invalidate() {
        cache = null;
    }

    public static List<AppInfo> all(Context c) {
        if (cache == null) cache = load(c);
        return cache;
    }

    private static List<AppInfo> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris;
        try {
            ris = pm.queryIntentActivities(i, 0);
        } catch (Throwable t) {
            ris = new ArrayList<ResolveInfo>();
        }
        List<AppInfo> out = new ArrayList<AppInfo>();
        Set<String> seen = new HashSet<String>();
        for (int k = 0; k < ris.size(); k++) {
            ResolveInfo ri = ris.get(k);
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            if (pkg == null || cls == null || !seen.add(pkg + "|" + cls)) continue;
            AppInfo a = new AppInfo();
            a.pkg = pkg;
            a.cls = cls;
            try {
                a.label = ri.loadLabel(pm).toString();
            } catch (Throwable t) {
                a.label = pkg;
            }
            try {
                a.icon = ri.loadIcon(pm);
            } catch (Throwable t) {
                a.icon = null;
            }
            out.add(a);
        }
        Collections.sort(out, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo x, AppInfo y) {
                String a = x.label == null ? "" : x.label;
                String b = y.label == null ? "" : y.label;
                return a.compareToIgnoreCase(b);
            }
        });
        return out;
    }

    public static AppInfo find(Context c, String key) {
        if (key == null || key.length() == 0) return null;
        List<AppInfo> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (key.equals(list.get(i).key())) return list.get(i);
        }
        return null;
    }

    /** 依關鍵字挑出第一個符合的 App，用於初次啟動的預設配置 */
    public static AppInfo match(Context c, String[] keywords, String[] avoidPkgs, Set<String> used) {
        List<AppInfo> list = all(c);
        for (int k = 0; k < keywords.length; k++) {
            String kw = keywords[k].toLowerCase();
            for (int i = 0; i < list.size(); i++) {
                AppInfo a = list.get(i);
                if (used != null && used.contains(a.key())) continue;
                String hay = (a.label == null ? "" : a.label).toLowerCase() + " " + a.pkg.toLowerCase();
                if (!hay.contains(kw)) continue;
                boolean bad = false;
                if (avoidPkgs != null) {
                    for (int j = 0; j < avoidPkgs.length; j++) {
                        if (hay.contains(avoidPkgs[j])) {
                            bad = true;
                            break;
                        }
                    }
                }
                if (!bad) return a;
            }
        }
        return null;
    }
}
