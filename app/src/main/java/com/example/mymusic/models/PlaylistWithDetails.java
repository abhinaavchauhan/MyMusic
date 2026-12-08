package com.example.mymusic.models;

/**
 * Projection model for displaying playlists with computed song count and cover artwork.
 */
public class PlaylistWithDetails {
    public long id;
    public String name;
    public long dateCreated;
    public String artworkUri;
    public int sortOrder;
    public int songCount;
    public String firstSongArtworkUri;

    public String getDisplayArtworkUri() {
        if (artworkUri != null && !artworkUri.isEmpty()) {
            return artworkUri;
        }
        return firstSongArtworkUri;
    }
}
