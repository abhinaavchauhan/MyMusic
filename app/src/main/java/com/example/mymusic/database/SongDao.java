package com.example.mymusic.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mymusic.models.Song;

import java.util.List;

/**
 * Data Access Object for local songs, favorites, playback history, and search.
 */
@Dao
public interface SongDao {

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    LiveData<List<Song>> getAllSongs();

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    List<Song> getAllSongsSync();

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    Song getSongByIdSync(long songId);

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    LiveData<List<Song>> getFavoriteSongs();

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    LiveData<List<Song>> getRecentlyPlayedSongs(int limit);

    @Query("SELECT * FROM songs WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
    LiveData<List<Song>> getMostPlayedSongs(int limit);

    @Query("SELECT * FROM songs ORDER BY dateAdded DESC LIMIT :limit")
    LiveData<List<Song>> getRecentlyAddedSongs(int limit);

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
    LiveData<List<Song>> getSongsByAlbum(long albumId);

    @Query("SELECT * FROM songs WHERE artist = :artist ORDER BY album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    LiveData<List<Song>> getSongsByArtist(String artist);

    @Query("SELECT * FROM songs WHERE folderPath = :folderPath ORDER BY title COLLATE NOCASE ASC")
    LiveData<List<Song>> getSongsByFolder(String folderPath);

    @Query("SELECT * FROM songs WHERE LOWER(data) LIKE '%/download/%' OR LOWER(data) LIKE '%/downloads/%' ORDER BY dateAdded DESC")
    LiveData<List<Song>> getDownloadFolderSongs();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Song song);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<Song> songs);

    @Delete
    void delete(Song song);

    @Query("DELETE FROM songs WHERE id IN (:songIds)")
    void deleteByIds(List<Long> songIds);

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :songId")
    void updateFavorite(long songId, boolean favorite);

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :songId")
    void recordPlayback(long songId, long timestamp);

    @Query("UPDATE songs SET lastPlayedAt = 0, playCount = 0")
    void clearPlaybackHistory();

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC")
    LiveData<List<Song>> searchSongs(String query);

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC")
    List<Song> searchSongsSync(String query);
}
