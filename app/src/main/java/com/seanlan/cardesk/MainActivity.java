package com.seanlan.cardesk;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    static final String PREFS = "cardesk";

    SharedPreferences sp;
    AudioManager am;
    final Handler ui = new Handler(Looper.getMainLooper());

    FrameLayout root;
    BgView bg;
    TextView clock, dateTv, mediaState, mediaSub, tvWifi, tvBat;
    LinearLayout dots, dockBar;
    Pager pager;
    View quickPanel;
    TextView btnMute, btnKeep;

    final List<Tile> gridTiles = new ArrayList<Tile>();
    final List<Tile> dockTiles = new ArrayList<Tile>();

    int cols = 3, rows = 2, perPage = 6;
    boolean use24 = true, showSec = false, keepOn = true;

    Runnable tick;

    BroadcastReceiver pkgReceiver;

    // ---------------------------------------------------------------- 生命週期

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        Ui.ACCENT = sp.getInt("accent", 0xFFE7B15A);
        use24 = sp.getBoolean("h24", true);
        showSec = sp.getBoolean("sec", false);
        keepOn = sp.getBoolean("keep", true);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        applyWindowFlags();
        ensureDefaults();
        buildUi();
        applyWindowFlags();
        startTick();

        pkgReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                AppRepo.invalidate();
                ensureDefaults();
                buildUi();
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        try {
            registerReceiver(pkgReceiver, f);
        } catch (Throwable t) {
            // ignore
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyWindowFlags();
        if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        MediaWatcher.refreshNow();
        updateMediaState();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tick != null) ui.removeCallbacks(tick);
        try {
            if (pkgReceiver != null) unregisterReceiver(pkgReceiver);
        } catch (Throwable t) {
        }
    }

    @Override
    public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        buildUi();
    }

    @Override
    public void onBackPressed() {
        if (quickPanel != null && quickPanel.getVisibility() == View.VISIBLE) {
            hideQuick();
            return;
        }
        // 桌面不退出，避免按到返回鍵就回到系統空桌面
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU) {
            showQuick();
            return true;
        }
        return super.onKeyDown(code, e);
    }

    void applyWindowFlags() {
        try {
            Window w = getWindow();
            w.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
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
            // 有些車機 ROM 的 Window 實作不完整，忽略即可
        }
    }

    // ---------------------------------------------------------------- 預設配置

    void ensureDefaults() {
        if (sp.getBoolean("seeded", false)) return;
        SharedPreferences.Editor e = sp.edit();
        Set<String> used = new HashSet<String>();

        String[] navK = {"高德", "amap", "百度地图", "百度地圖", "baidu", "google maps", "map", "導航", "导航", "here", "waze"};
        String[] musK = {"qqmusic", "qq音乐", "qq音樂", "netease", "网易云", "網易雲", "kugou", "酷狗", "kuwo", "酷我", "spotify", "youtube music", "yt music", "汽水", "music", "音樂", "音乐", "播放器"};
        String[] phoneK = {"电话", "電話", "phone", "dialer", "contacts", "联系人", "聯絡人"};
        String[] videoK = {"youtube", "bilibili", "哔哩", "愛奇藝", "爱奇艺", "腾讯视频", "腾讯", "video", "视频", "视频"};
        String[] radioK = {"收音机", "收音機", "radio", "fm"};
        String[] setK = {"settings", "设置", "設定"};

        AppInfo a;
        a = pick(e, used, navK);
        put(e, "dock0", a);
        a = pick(e, used, musK);
        put(e, "dock1", a);
        a = pick(e, used, phoneK);
        put(e, "dock2", a);
        a = pick(e, used, radioK);
        put(e, "dock3", a);

        // 桌面第一頁：導航、音樂、電話、影片、收音機、設定，其餘依序補滿
        int slot = 0;
        String[][] seedKeys = {navK, musK, phoneK, videoK, radioK, setK};
        for (int i = 0; i < seedKeys.length && slot < AppRepo.SLOTS; i++) {
            AppInfo m = AppRepo.match(this, seedKeys[i], null, used);
            if (m == null) continue;
            put(e, "slot" + slot, m);
            used.add(m.key());
            slot++;
        }
        List<AppInfo> all = AppRepo.all(this);
        for (int i = 0; i < all.size() && slot < AppRepo.SLOTS; i++) {
            AppInfo x = all.get(i);
            if (used.contains(x.key())) continue;
            put(e, "slot" + slot, x);
            used.add(x.key());
            slot++;
        }
        e.putBoolean("seeded", true);
        e.apply();
    }

    AppInfo pick(SharedPreferences.Editor e, Set<String> used, String[] keys) {
        AppInfo a = AppRepo.match(this, keys, null, used);
        if (a != null) used.add(a.key());
        return a;
    }

    void put(SharedPreferences.Editor e, String key, AppInfo a) {
        if (a == null) e.remove(key);
        else e.putString(key, a.key());
    }

    // ---------------------------------------------------------------- 介面組裝

    void buildUi() {
        lastW = -1;
        lastH = -1;
        root = new FrameLayout(this);
        bg = new BgView(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        boolean portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int px = Ui.dp(this, 16);
        col.setPadding(px, Ui.dp(this, 6), px, Ui.dp(this, 10));
        col.addView(buildTopBar(), new LinearLayout.LayoutParams(-1, Ui.dp(this, 34)));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(portrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (portrait) {
            body.addView(buildLeft(), new LinearLayout.LayoutParams(-1, 0, 0.38f));
            body.addView(buildPagerArea(), new LinearLayout.LayoutParams(-1, 0, 0.62f));
        } else {
            body.addView(buildLeft(), new LinearLayout.LayoutParams(0, -1, 0.29f));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -1, 0.71f);
            rp.leftMargin = Ui.dp(this, 14);
            body.addView(buildPagerArea(), rp);
        }
        col.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        col.addView(buildDock(), new LinearLayout.LayoutParams(-1, Ui.dp(this, 92)));

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        quickPanel = buildQuickPanel();
        FrameLayout.LayoutParams qp = new FrameLayout.LayoutParams(
                Math.min(Ui.dp(this, 420), getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 48)),
                FrameLayout.LayoutParams.WRAP_CONTENT);
        qp.leftMargin = Ui.dp(this, 16);
        qp.topMargin = Ui.dp(this, 8);
        quickPanel.setVisibility(View.GONE);
        root.addView(quickPanel, qp);

        setContentView(root);
        updateClock();
    }

    View buildTopBar() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);

        TextView brand = new TextView(this);
        brand.setText("CAR DESK");
        brand.setTextColor(Ui.alpha(Ui.DIM, 220));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        brand.setLetterSpacing(0.32f);
        r.addView(brand, new LinearLayout.LayoutParams(-2, -2));

        View sp1 = new View(this);
        r.addView(sp1, new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        tvWifi = miniText();
        tvBat = miniText();
        tvWifi.setText("Wi-Fi");
        status.addView(tvWifi);
        View gap1 = new View(this);
        status.addView(gap1, new LinearLayout.LayoutParams(Ui.dp(this, 14), 1));
        status.addView(tvBat);
        r.addView(status, new LinearLayout.LayoutParams(-2, -2));

        View gap2 = new View(this);
        r.addView(gap2, new LinearLayout.LayoutParams(Ui.dp(this, 14), 1));

        r.addView(iconButton(R.drawable.ic_bright, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQuick();
            }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
        View gap3 = new View(this);
        r.addView(gap3, new LinearLayout.LayoutParams(Ui.dp(this, 8), 1));
        r.addView(iconButton(R.drawable.ic_settings, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));
        return r;
    }

    TextView miniText() {
        TextView t = new TextView(this);
        t.setTextColor(Ui.alpha(Ui.DIM, 220));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        t.setLetterSpacing(0.08f);
        return t;
    }

    ImageButton iconButton(int res, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setColorFilter(Ui.alpha(Ui.DIM, 235));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setPadding(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        b.setBackground(Ui.ripple(this, 0x0FFFFFFF, Ui.dp(this, 1), 0x1AFFFFFF, Ui.dp(this, 12)));
        b.setOnClickListener(l);
        return b;
    }

    View buildLeft() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);

        clock = new TextView(this);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setTextColor(Ui.lighten(Ui.ACCENT, 0.45f));
        clock.setIncludeFontPadding(false);
        clock.setGravity(Gravity.START | Gravity.BOTTOM);
        clock.setSingleLine(true);
        clock.setMaxLines(1);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 54);
        clock.setShadowLayer(Ui.dp(this, 20), 0, 0, Ui.alpha(Ui.ACCENT, 0x66));
        v.addView(clock, new LinearLayout.LayoutParams(-1, 0, 1f));

        dateTv = new TextView(this);
        dateTv.setTextColor(Ui.DIM);
        dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        dateTv.setLetterSpacing(0.14f);
        dateTv.setSingleLine(true);
        dateTv.setMaxLines(1);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = Ui.dp(this, 2);
        v.addView(dateTv, dl);

        View media = buildMediaCard();
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, Ui.dp(this, 74));
        ml.topMargin = Ui.dp(this, 12);
        v.addView(media, ml);
        return v;
    }

    View buildMediaCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.card(Ui.CARD, Ui.dp(this, 1), Ui.CARD_LINE, Ui.dp(this, 14)));
        card.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        mediaState = new TextView(this);
        mediaState.setText("待機中");
        mediaState.setTextColor(Ui.TEXT);
        mediaState.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        mediaState.setSingleLine(true);
        mediaState.setMaxLines(1);
        mediaState.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mediaSub = new TextView(this);
        mediaSub.setText("媒 體");
        mediaSub.setTextColor(Ui.alpha(Ui.ACCENT, 225));
        mediaSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        mediaSub.setSingleLine(true);
        mediaSub.setMaxLines(1);
        mediaSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(mediaSub);
        text.addView(mediaState);
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));

        card.addView(mediaBtn(R.drawable.ic_prev, KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        card.addView(mediaBtn(R.drawable.ic_play, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        card.addView(mediaBtn(R.drawable.ic_next, KeyEvent.KEYCODE_MEDIA_NEXT));
        return card;
    }

    View mediaBtn(int res, final int keyCode) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res);
        b.setColorFilter(Ui.TEXT);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        b.setBackground(Ui.ripple(this, 0x14FFFFFF, 0, 0, Ui.dp(this, 10)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        lp.leftMargin = Ui.dp(this, 2);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mediaKey(keyCode);
            }
        });
        return b;
    }

    View buildPagerArea() {
        FrameLayout area = new FrameLayout(this);
        area.setPadding(0, 0, 0, Ui.dp(this, 14));
        pager = new Pager(this);
        area.addView(pager, new FrameLayout.LayoutParams(-1, -1));

        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(-2, Ui.dp(this, 12),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dl.bottomMargin = Ui.dp(this, 1);
        area.addView(dots, dl);

        pager.setOnPageChanged(new Pager.OnPageChanged() {
            @Override
            public void onPage(int index, int total) {
                markDots(index);
            }
        });

        area.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                int w = r - l;
                int h = b - t;
                if (w <= 0 || h <= 0) return;
                if (Math.abs(w - lastW) <= 2 && Math.abs(h - lastH) <= 2) return;
                lastW = w;
                lastH = h;
                rebuildPages(w, h);
            }
        });
        return area;
    }

    int lastW = -1, lastH = -1;

    void rebuildPages(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        int wdp = (int) (w / d);
        int hdp = (int) (h / d);
        int target = wdp < 340 ? 104 : (wdp < 470 ? 118 : 134);
        int c = Math.max(2, Math.min(5, (int) Math.floor((wdp + 14) / (float) (target + 14))));
        int r = hdp >= 190 ? 2 : 1;
        if (r < 1) r = 1;
        cols = c;
        rows = r;
        perPage = c * r;

        pager.clear();
        gridTiles.clear();
        int pages = (AppRepo.SLOTS + perPage - 1) / perPage;
        for (int p = 0; p < pages; p++) {
            pager.addPage(buildPage(p));
        }
        pager.setPageWidth(w);
        buildDots(pages);
    }

    View buildPage(int page) {
        PageGrid g = new PageGrid(this, cols, rows, 10);
        int base = page * perPage;
        for (int i = 0; i < perPage; i++) {
            int slot = base + i;
            Tile t = new Tile(this);
            t.slot = slot;
            bindTile(t, slot);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Tile tt = (Tile) v;
                    if (tt.app != null) launch(tt.app);
                    else pickSlot(tt);
                }
            });
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    pickSlot((Tile) v);
                    return true;
                }
            });
            gridTiles.add(t);
            if (slot < AppRepo.SLOTS) g.addView(t);
        }
        return g;
    }

    void bindTile(Tile t, int slot) {
        AppInfo a = AppRepo.find(this, sp.getString("slot" + slot, null));
        if (a == null) t.setEmpty(true);
        else t.setApp(a);
    }

    void buildDots(int n) {
        dots.removeAllViews();
        for (int i = 0; i < n; i++) {
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6));
            lp.leftMargin = Ui.dp(this, 3);
            lp.rightMargin = Ui.dp(this, 3);
            v.setLayoutParams(lp);
            v.setBackground(dotDrawable(false));
            dots.addView(v);
        }
        markDots(0);
    }

    Drawable dotDrawable(boolean on) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(on ? Ui.ACCENT : 0x3DFFFFFF);
        return g;
    }

    void markDots(int index) {
        for (int i = 0; i < dots.getChildCount(); i++) {
            dots.getChildAt(i).setBackground(dotDrawable(i == index));
        }
    }

    View buildDock() {
        LinearLayout d = new LinearLayout(this);
        d.setOrientation(LinearLayout.HORIZONTAL);
        dockTiles.clear();

        String[][] seeds = {{"dock0", "導航"}, {"dock1", "音樂"}, {"dock2", "電話"}, {"dock3", "收音機"}};
        for (int i = 0; i < 4; i++) {
            final Tile t = new Tile(this);
            t.dockSlot = i;
            AppInfo a = AppRepo.find(this, sp.getString(seeds[i][0], null));
            if (a != null) t.setApp(a);
            else t.setCustom(new Tile.PlusDrawable(Ui.alpha(Ui.DIM, 130)), seeds[i][1], "empty");
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Tile tt = (Tile) v;
                    if (tt.app != null) launch(tt.app);
                    else pickDock(tt);
                }
            });
            t.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    pickDock((Tile) v);
                    return true;
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            lp.rightMargin = Ui.dp(this, 10);
            d.addView(t, lp);
            dockTiles.add(t);
        }

        Tile drawer = new Tile(this);
        drawer.setCustom(new Tile.DotsDrawable(Ui.ACCENT), "全部應用", "drawer");
        drawer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDrawer();
            }
        });
        d.addView(drawer, new LinearLayout.LayoutParams(0, -1, 1f));
        dockTiles.add(drawer);

        int pad = Ui.dp(this, 6);
        d.setPadding(pad, pad, pad, pad);
        FrameLayout panel = new FrameLayout(this);
        panel.setBackground(Ui.card(0x14FFFFFF, Ui.dp(this, 1), 0x24FFFFFF, Ui.dp(this, 20)));
        panel.addView(d, new FrameLayout.LayoutParams(-1, -1));
        return panel;
    }

    // ---------------------------------------------------------------- 互動

    void pickSlot(final Tile t) {
        if (t.slot < 0) return;
        LinearLayout box = overlayBox("選擇 App", "點一下就能套用到這個位置");
        box.addView(appPickerGrid(new PickCallback() {
            @Override
            public void onPick(AppInfo a) {
                sp.edit().putString("slot" + t.slot, a == null ? null : a.key()).apply();
                if (a == null) {
                    sp.edit().remove("slot" + t.slot).apply();
                    t.setEmpty(true);
                } else {
                    t.setApp(a);
                }
            }
        }), new LinearLayout.LayoutParams(-1, 0, 1f));
        showOverlayBox(box, 0.80f);
    }

    void pickDock(final Tile t) {
        if (t.dockSlot < 0) return;
        LinearLayout box = overlayBox("底部快捷鍵", "選擇要固定在這顆大按鍵上的 App");
        box.addView(appPickerGrid(new PickCallback() {
            @Override
            public void onPick(AppInfo a) {
                if (a == null) {
                    sp.edit().remove("dock" + t.dockSlot).apply();
                } else {
                    sp.edit().putString("dock" + t.dockSlot, a.key()).apply();
                    t.setApp(a);
                }
            }
        }), new LinearLayout.LayoutParams(-1, 0, 1f));
        showOverlayBox(box, 0.80f);
    }

    interface PickCallback {
        void onPick(AppInfo a);
    }

    View appPickerGrid(final PickCallback cb) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final FlowGrid grid = new FlowGrid(this, 10, 112);
        final List<Tile> tiles = new ArrayList<Tile>();
        List<AppInfo> all = AppRepo.all(this);
        for (int i = 0; i < all.size(); i++) {
            final AppInfo a = all.get(i);
            Tile t = new Tile(this);
            t.setApp(a);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cb.onPick(a);
                    dismissOverlay();
                }
            });
            tiles.add(t);
            grid.addView(t);
        }
        sv.addView(grid, new ScrollView.LayoutParams(-1, -2));
        sv.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                return false;
            }
        });
        return sv;
    }

    void openDrawer() {
        LinearLayout box = overlayBox("全部應用", "共 " + AppRepo.all(this).size() + " 個 App");
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        FlowGrid grid = new FlowGrid(this, 10, 104);
        List<AppInfo> all = AppRepo.all(this);
        for (int i = 0; i < all.size(); i++) {
            final AppInfo a = all.get(i);
            Tile t = new Tile(this);
            t.setApp(a);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launch(a);
                    dismissOverlay();
                }
            });
            grid.addView(t);
        }
        sv.addView(grid, new ScrollView.LayoutParams(-1, -2));
        box.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        showOverlayBox(box, 0.86f);
    }

    Overlay currentOverlay;

    void showOverlayBox(View box, float dim) {
        showOverlayBox(box, dim, true);
    }

    void showOverlayBox(View box, float dim, boolean full) {
        dismissOverlay();
        Overlay o = new Overlay(this, box, dim, full);
        currentOverlay = o;
        try {
            o.show();
        } catch (Throwable t) {
            toast("無法開啟視窗");
        }
    }

    void dismissOverlay() {
        if (currentOverlay != null) {
            try {
                currentOverlay.dismiss();
            } catch (Throwable t) {
            }
            currentOverlay = null;
        }
    }

    LinearLayout overlayBox(String title, String hint) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.card(0xFF161D28, Ui.dp(this, 1), Ui.alpha(Ui.ACCENT, 0x40), Ui.dp(this, 20)));
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 16));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setLetterSpacing(0.04f);
        head.addView(t);
        TextView h = new TextView(this);
        h.setText("   " + hint);
        h.setTextColor(Ui.DIM);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        head.addView(h);
        View s = new View(this);
        head.addView(s, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView close = new TextView(this);
        close.setText("關閉");
        close.setTextColor(Ui.alpha(Ui.ACCENT, 240));
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        close.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissOverlay();
            }
        });
        head.addView(close);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.bottomMargin = Ui.dp(this, 10);
        box.addView(head, hl);
        return box;
    }

    void openSettings() {
        LinearLayout box = overlayBox("設定", "所有變更即時生效");
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        // 強調色
        list.addView(label("強調色（" + Ui.ACCENTS.length + " 套，點一下即換）"));
        LinearLayout rowA = new LinearLayout(this);
        rowA.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout rowB = new LinearLayout(this);
        rowB.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < Ui.ACCENTS.length; i++) {
            final int color = Ui.ACCENTS[i];
            LinearLayout b = colorChip(color, Ui.ACCENT_NAMES[i]);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Ui.ACCENT = color;
                    sp.edit().putInt("accent", color).apply();
                    dismissOverlay();
                    buildUi();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.rightMargin = Ui.dp(this, 6);
            if (i < 6) rowA.addView(b, lp);
            else rowB.addView(b, lp);
        }
        list.addView(rowA, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams rl2 = new LinearLayout.LayoutParams(-1, -2);
        rl2.topMargin = Ui.dp(this, 6);
        list.addView(rowB, rl2);

        // 自訂色相
        list.addView(label("自訂色相（拖動＝任意顏色）"));
        list.addView(hueRow());

        list.addView(toggleRow("24 小時制", use24, new Runnable() {
            public void run() {
                use24 = !use24;
                sp.edit().putBoolean("h24", use24).apply();
                updateClock();
            }
        }));
        list.addView(toggleRow("時鐘顯示秒數", showSec, new Runnable() {
            public void run() {
                showSec = !showSec;
                sp.edit().putBoolean("sec", showSec).apply();
                updateClock();
            }
        }));
        list.addView(toggleRow("螢幕保持常亮", keepOn, new Runnable() {
            public void run() {
                keepOn = !keepOn;
                sp.edit().putBoolean("keep", keepOn).apply();
                if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        }));

        list.addView(linkRow("音樂資訊（歌名／歌手）", notifGranted() ? "已授權" : "去授權", new Runnable() {
            public void run() {
                try {
                    startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                } catch (Throwable t) {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                    } catch (Throwable t2) {
                        toast("此車機找不到通知存取權頁面");
                    }
                }
            }
        }));
        list.addView(linkRow("設為預設桌面", "開啟設定", new Runnable() {
            public void run() {
                openHomeSettings();
            }
        }));

        TextView tip = new TextView(this);
        tip.setText("小提示：長按任何大圖示＝更換 App；左右滑動＝換頁；頂部 ⚙ ＝設定。");
        tip.setTextColor(Ui.DIM);
        tip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = Ui.dp(this, 14);
        list.addView(tip, tl);

        ScrollView sv = new ScrollView(this);
        sv.addView(list, new ScrollView.LayoutParams(-1, -2));
        box.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        showOverlayBox(box, 0.72f, false);
    }

    TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Ui.DIM);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        t.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Ui.dp(this, 12);
        lp.bottomMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        return t;
    }

    LinearLayout colorChip(int color, String name) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackground(Ui.ripple(this, 0x0FFFFFFF, Ui.dp(this, 1), Ui.CARD_LINE, Ui.dp(this, 12)));
        v.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        View dot = new View(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(color);
        dot.setBackground(g);
        v.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Ui.dp(this, 6);
        v.addView(t, lp);
        return v;
    }

    View hueRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.ripple(this, 0x0AFFFFFF, Ui.dp(this, 1), 0x14FFFFFF, Ui.dp(this, 12)));
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));

        final View dot = new View(this);
        final android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(Ui.ACCENT);
        dot.setBackground(g);
        row.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));

        final SeekBar sb = new SeekBar(this);
        sb.setMax(359);
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(Ui.ACCENT, hsv);
        sb.setProgress((int) hsv[0]);
        sb.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 4), 0);
        try {
            sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x33FFFFFF));
        } catch (Throwable ignore) {
        }
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int col = Ui.hue(p);
                g.setColor(col);
                try {
                    s.setThumbTintList(android.content.res.ColorStateList.valueOf(col));
                    s.setProgressTintList(android.content.res.ColorStateList.valueOf(col));
                } catch (Throwable ignore) {
                }
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
                Ui.ACCENT = Ui.hue(s.getProgress());
                sp.edit().putInt("accent", Ui.ACCENT).apply();
                dismissOverlay();
                buildUi();
            }
        });
        row.addView(sb, new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f));
        return row;
    }

    View toggleRow(String name, boolean on, final Runnable action) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.ripple(this, 0x0AFFFFFF, Ui.dp(this, 1), 0x14FFFFFF, Ui.dp(this, 12)));
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView val = new TextView(this);
        val.setText(on ? "開" : "關");
        val.setTextColor(on ? Ui.ACCENT : Ui.DIM);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(val);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
                boolean now = "關".contentEquals(val.getText());
                val.setText(now ? "開" : "關");
                val.setTextColor(now ? Ui.ACCENT : Ui.DIM);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 8);
        row.setLayoutParams(lp);
        return row;
    }

    View linkRow(String name, String value, final Runnable action) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.ripple(this, 0x0AFFFFFF, Ui.dp(this, 1), 0x14FFFFFF, Ui.dp(this, 12)));
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView val = new TextView(this);
        val.setText(value + "  ›");
        val.setTextColor(Ui.ACCENT);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(val);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 8);
        row.setLayoutParams(lp);
        return row;
    }

    boolean notifGranted() {
        try {
            String s = android.provider.Settings.Secure.getString(
                    getContentResolver(), "enabled_notification_listeners");
            return s != null && s.contains(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    void openHomeSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
            return;
        } catch (Throwable ignore) {
        }
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
        } catch (Throwable t) {
            toast("此車機沒有預設桌面設定頁，請按 Home 鍵或改用 ADB 指令");
        }
    }

    // ---------------------------------------------------------------- 快捷面板

    View buildQuickPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackground(Ui.card(0xFF161D28, Ui.dp(this, 1), Ui.alpha(Ui.ACCENT, 0x4D), Ui.dp(this, 18)));
        p.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText("快捷控制");
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView c = new TextView(this);
        c.setText("收起");
        c.setTextColor(Ui.alpha(Ui.ACCENT, 240));
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        c.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideQuick();
            }
        });
        head.addView(c);
        p.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // 亮度
        float cur = getWindow().getAttributes().screenBrightness;
        int bright = cur < 0 ? 200 : (int) (cur * 255);
        p.addView(seekRow("亮度", 255, bright, new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = Math.max(0.06f, progress / 255f);
                getWindow().setAttributes(lp);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        }));

        // 音量
        int max = am != null ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int vol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 8;
        p.addView(seekRow("音量", max, vol, new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
            }
        }));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        btnMute = pill("靜音");
        btnMute.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (am == null) return;
                int v0 = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                am.setStreamVolume(AudioManager.STREAM_MUSIC, v0 == 0 ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2 : 0, 0);
                btnMute.setText(v0 == 0 ? "靜音" : "已靜音");
            }
        });
        row.addView(btnMute, new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));

        btnKeep = pill(keepOn ? "螢幕常亮 開" : "螢幕常亮 關");
        btnKeep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                keepOn = !keepOn;
                sp.edit().putBoolean("keep", keepOn).apply();
                if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                btnKeep.setText(keepOn ? "螢幕常亮 開" : "螢幕常亮 關");
            }
        });
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1.3f);
        klp.leftMargin = Ui.dp(this, 10);
        row.addView(btnKeep, klp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = Ui.dp(this, 10);
        p.addView(row, rlp);
        return p;
    }

    View seekRow(String name, final int max, int value, SeekBar.OnSeekBarChangeListener l) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextColor(Ui.DIM);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        t.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = Ui.dp(this, 10);
        v.addView(t, tl);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, value)));
        sb.setOnSeekBarChangeListener(l);
        try {
            sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x33FFFFFF));
        } catch (Throwable ignore) {
        }
        v.addView(sb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 34)));
        return v;
    }

    TextView pill(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        t.setBackground(Ui.ripple(this, 0x14FFFFFF, Ui.dp(this, 1), 0x24FFFFFF, Ui.dp(this, 12)));
        return t;
    }

    void showQuick() {
        if (quickPanel == null) return;
        quickPanel.setVisibility(View.VISIBLE);
        quickPanel.setAlpha(0f);
        quickPanel.setTranslationY(-Ui.dp(this, 26));
        quickPanel.animate().alpha(1f).translationY(0f).setDuration(170).start();
    }

    void hideQuick() {
        if (quickPanel == null) return;
        quickPanel.animate().alpha(0f).translationY(-Ui.dp(this, 26)).setDuration(140)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        quickPanel.setVisibility(View.GONE);
                    }
                }).start();
    }

    // ---------------------------------------------------------------- 時鐘 / 狀態

    void startTick() {
        tick = new Runnable() {
            int n = 0;
            @Override
            public void run() {
                updateClock();
                updateStatus();
                if (n++ % 3 == 0) MediaWatcher.refreshNow();
                updateMediaState();
                ui.postDelayed(this, 1000);
            }
        };
        ui.post(tick);
    }

    void updateClock() {
        Calendar c = Calendar.getInstance();
        String pattern = use24 ? (showSec ? "HH:mm:ss" : "HH:mm") : (showSec ? "h:mm:ss" : "h:mm");
        if (clock != null) {
            clock.setText(new SimpleDateFormat(pattern, Locale.US).format(c.getTime()));
            fitClockSize();
        }
        if (dateTv != null) {
            String d = new SimpleDateFormat("M月d日", Locale.CHINA).format(c.getTime());
            String w = new SimpleDateFormat("EEEE", Locale.CHINA).format(c.getTime());
            dateTv.setText(d + "  ·  " + w + "  ·  " + new SimpleDateFormat("yyyy", Locale.US).format(c.getTime()));
        }
    }

    /** 依實際欄寬把時鐘字級縮到剛好一行，永不換行、不裁切。 */
    void fitClockSize() {
        if (clock == null) return;
        int avail = clock.getWidth() - clock.getPaddingLeft() - clock.getPaddingRight();
        if (avail <= 0) {
            clock.post(new Runnable() {
                @Override
                public void run() {
                    fitClockSize();
                }
            });
            return;
        }
        String s = clock.getText() == null ? "" : clock.getText().toString();
        if (s.length() == 0) return;
        float max = Ui.dp(this, 92), min = Ui.dp(this, 18);
        android.graphics.Paint p = clock.getPaint();
        float lo = min, hi = max;
        for (int i = 0; i < 16; i++) {
            float mid = (lo + hi) / 2f;
            p.setTextSize(mid);
            if (p.measureText(s) <= avail * 0.98f) lo = mid;
            else hi = mid;
        }
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, lo);
    }

    void updateStatus() {
        if (tvWifi != null) {
            boolean on = false;
            try {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                on = wm != null && wm.isWifiEnabled();
            } catch (Throwable t) {
            }
            tvWifi.setText(on ? "Wi-Fi" : "Wi-Fi —");
            tvWifi.setTextColor(on ? Ui.alpha(Ui.TEXT, 235) : Ui.alpha(Ui.DIM, 170));
        }
        if (tvBat != null) {
            try {
                Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
                int scale = i == null ? 100 : i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int pct = scale > 0 ? level * 100 / scale : 0;
                int st = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                boolean charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
                tvBat.setText(pct + "%" + (charging ? " ⚡" : ""));
            } catch (Throwable t) {
            }
        }
    }

    void updateMediaState() {
        if (mediaState == null || am == null) return;
        boolean playing = false;
        try {
            playing = am.isMusicActive();
        } catch (Throwable t) {
        }
        MediaInfo mi = MediaWatcher.STATE.get();
        String title = mi == null ? "" : mi.title.trim();
        String artist = mi == null ? "" : mi.artist.trim();
        if (mediaSub != null) {
            mediaSub.setText(artist.length() == 0 ? "媒 體" : artist);
            mediaSub.setTextColor(playing ? Ui.alpha(Ui.ACCENT, 240) : Ui.alpha(Ui.ACCENT, 170));
        }
        if (title.length() > 0) {
            mediaState.setText(title);
            mediaState.setTextColor(playing ? Ui.alpha(Ui.TEXT, 245) : Ui.alpha(Ui.TEXT, 160));
        } else {
            mediaState.setText(playing ? "音樂播放中" : "待機中");
            mediaState.setTextColor(playing ? Ui.alpha(Ui.ACCENT, 245) : Ui.alpha(Ui.TEXT, 200));
        }
    }

    void mediaKey(int code) {
        try {
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        } catch (Throwable t) {
            toast("此車機不支援媒體按鍵");
        }
    }

    // ---------------------------------------------------------------- 啟動 App

    void launch(AppInfo a) {
        if (a == null) return;
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(new ComponentName(a.pkg, a.cls));
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (Throwable t) {
            toast("無法開啟：" + a.label);
        }
    }

    void toast(String s) {
        try {
            android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
        }
    }
}



