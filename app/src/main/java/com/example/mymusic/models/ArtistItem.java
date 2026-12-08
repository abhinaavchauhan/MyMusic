package com.example.mymusic.models;

/**
 * Aggregated Artist summary derived from the local songs library.
 */
public class ArtistItem {
    public final String artistName;
    public final int songCount;
    public final int albumCount;
    public final String artworkUri;

    public ArtistItem(String artistName, int songCount, int albumCount, String artworkUri) {
        this.artistName = artistName != null && !artistName.isEmpty() ? artistName : "Unknown Artist";
        this.songCount = songCount;
        this.albumCount = albumCount;
        this.artworkUri = artworkUri;
    }
}
