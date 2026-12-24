package com.seanlan.cardesk;

import android.content.ComponentName;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 讀取系統目前的媒體工作階段（MediaSession），把歌名／歌手放進 STATE 供桌面顯示。
 * 需要「通知存取權」授權；未授權時不會崩，STATE 保持空白。
 */
public class MediaWatcher extends NotificationListenerService {

    public static final AtomicReference<MediaInfo> STATE =
            new AtomicReference<MediaInfo>(new MediaInfo("", ""));

    private static volatile MediaWatcher INSTANCE;

    private MediaSessionManager msm;
    private MediaController controller;

    private final MediaSessionManager.OnActiveSessionsChangedListener changed =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override
                public void onActiveSessionsChanged(List<MediaController> list) {
                    refresh();
                }
            };

    @Override
    public void onListenerConnected() {
        INSTANCE = this;
        refresh();
    }

    @Override
    public void onDestroy() {
        if (INSTANCE == this) INSTANCE = null;
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        refresh();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        refresh();
    }

    /** 由桌面每秒（或每數秒）呼叫，確保歌名跟著換曲更新。 */
    public static void refreshNow() {
        MediaWatcher w = INSTANCE;
        if (w != null) w.refresh();
    }

    private ComponentName me() {
        return new ComponentName(this, MediaWatcher.class);
    }

    private void refresh() {
        try {
            if (msm == null) msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            if (msm == null) {
                STATE.set(new MediaInfo("", ""));
                return;
            }
            List<MediaController> list = msm.getActiveSessions(me());
            MediaController playing = null;
            MediaController any = null;
            if (list != null) {
                for (MediaController c : list) {
                    if (c == null) continue;
                    any = c;
                    PlaybackState ps = c.getPlaybackState();
                    if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) {
                        playing = c;
                        break;
                    }
                }
            }
            controller = playing != null ? playing : any;
            if (controller == null) {
                STATE.set(new MediaInfo("", ""));
                return;
            }
            MediaMetadata md = controller.getMetadata();
            String title = md == null ? "" : str(md.getText(MediaMetadata.METADATA_KEY_TITLE));
            String artist = "";
            if (md != null) {
                artist = str(md.getText(MediaMetadata.METADATA_KEY_ARTIST));
                if (artist.length() == 0) artist = str(md.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
                if (artist.length() == 0) artist = str(md.getText(MediaMetadata.METADATA_KEY_ALBUM));
            }
            STATE.set(new MediaInfo(title, artist));
        } catch (Throwable t) {
            // 未取得「通知存取權」時 getActiveSessions 會丟 SecurityException，維持空白即可
        }
    }

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }
}
