package com.example.mymusic.models;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * Many-to-many join entity linking playlists and songs with explicit track ordering.
 */
@Entity(
        tableName = "playlist_song_cross_ref",
        primaryKeys = {"playlistId", "songId"},
        foreignKeys = {
                @ForeignKey(
                        entity = Playlist.class,
                        parentColumns = "id",
                        childColumns = "playlistId",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = Song.class,
                        parentColumns = "id",
                        childColumns = "songId",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"playlistId"}),
                @Index(value = {"songId"})
        }
)
public class PlaylistSongCrossRef {

    public long playlistId;
    public long songId;
    public int position;
    public long addedAt;

    public PlaylistSongCrossRef(long playlistId, long songId, int position, long addedAt) {
        this.playlistId = playlistId;
        this.songId = songId;
        this.position = position;
        this.addedAt = addedAt;
    }
}
