package com.example.mymusic.models;

/**
 * Aggregated Album summary derived from the local songs library.
 */
public class AlbumItem {
    public final long albumId;
    public final String albumName;
    public final String artistName;
    public final String artworkUri;
    public final int songCount;

    public AlbumItem(long albumId, String albumName, String artistName, String artworkUri, int songCount) {
        this.albumId = albumId;
        this.albumName = albumName != null && !albumName.isEmpty() ? albumName : "Unknown Album";
        this.artistName = artistName != null && !artistName.isEmpty() ? artistName : "Unknown Artist";
        this.artworkUri = artworkUri;
        this.songCount = songCount;
    }
}
