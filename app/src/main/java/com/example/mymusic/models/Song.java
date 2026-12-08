package com.example.mymusic.models;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.Objects;

/**
 * Room entity representing a local audio track and its persisted playback metadata.
 */
@Entity(tableName = "songs")
public class Song {
    @PrimaryKey
    public long id;

    public String title;
    public String artist;
    public String album;
    public String data; // local file path
    public long duration;
    public long albumId;
    public String artworkUri;

    public boolean isFavorite;
    public int playCount;
    public long lastPlayedAt;
    public long dateAdded;
    public String folderPath;
    public String folderName;
    public int trackNumber;
    public int year;
    public long size;

    @Ignore
    public Song(long id, String title, String artist, String album, String data, long duration, long albumId, String artworkUri) {
        this(id, title, artist, album, data, duration, albumId, artworkUri,
                false, 0, 0L, 0L, null, null, 0, 0, 0L);
    }

    public Song(long id, String title, String artist, String album, String data, long duration,
                long albumId, String artworkUri, boolean isFavorite, int playCount, long lastPlayedAt,
                long dateAdded, String folderPath, String folderName, int trackNumber, int year, long size) {
        this.id = id;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.data = data;
        this.duration = duration;
        this.albumId = albumId;
        this.artworkUri = artworkUri;
        this.isFavorite = isFavorite;
        this.playCount = playCount;
        this.lastPlayedAt = lastPlayedAt;
        this.dateAdded = dateAdded;
        this.folderPath = folderPath;
        this.folderName = folderName;
        this.trackNumber = trackNumber;
        this.year = year;
        this.size = size;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Song)) return false;
        Song song = (Song) o;
        return id == song.id
                && duration == song.duration
                && albumId == song.albumId
                && isFavorite == song.isFavorite
                && playCount == song.playCount
                && lastPlayedAt == song.lastPlayedAt
                && dateAdded == song.dateAdded
                && trackNumber == song.trackNumber
                && year == song.year
                && size == song.size
                && Objects.equals(title, song.title)
                && Objects.equals(artist, song.artist)
                && Objects.equals(album, song.album)
                && Objects.equals(data, song.data)
                && Objects.equals(artworkUri, song.artworkUri)
                && Objects.equals(folderPath, song.folderPath)
                && Objects.equals(folderName, song.folderName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, artist, album, data, duration, albumId, artworkUri,
                isFavorite, playCount, lastPlayedAt, dateAdded, folderPath, folderName, trackNumber, year, size);
    }
}
