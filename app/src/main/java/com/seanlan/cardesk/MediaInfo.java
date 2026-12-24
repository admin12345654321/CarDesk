package com.seanlan.cardesk;

/** 目前播放中的曲目資訊（取不到時 title/artist 皆為空字串）。 */
public class MediaInfo {
    public final String title;
    public final String artist;

    public MediaInfo(String title, String artist) {
        this.title = title == null ? "" : title;
        this.artist = artist == null ? "" : artist;
    }
}
