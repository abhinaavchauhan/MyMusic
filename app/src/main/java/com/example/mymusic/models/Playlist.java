package com.example.mymusic.models;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * Room entity representing a user-created playlist.
 */
@Entity(tableName = "playlists")
public class Playlist {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    public long dateCreated;
    public String artworkUri;
    public int sortOrder;

    @Ignore
    public Playlist(String name, long dateCreated) {
        this(name, dateCreated, null, 0);
    }

    public Playlist(String name, long dateCreated, String artworkUri, int sortOrder) {
        this.name = name;
        this.dateCreated = dateCreated;
        this.artworkUri = artworkUri;
        this.sortOrder = sortOrder;
    }
}
