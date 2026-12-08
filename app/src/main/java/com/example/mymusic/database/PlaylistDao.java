package com.example.mymusic.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.example.mymusic.models.Playlist;
import com.example.mymusic.models.PlaylistSongCrossRef;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.models.Song;

import java.util.List;

/**
 * Data Access Object for playlists and playlist-song relationships.
 */
@Dao
public interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY dateCreated DESC")
    LiveData<List<Playlist>> getAllPlaylists();

    @Query("SELECT p.id, p.name, p.dateCreated, p.artworkUri, p.sortOrder, " +
            "COUNT(ps.songId) AS songCount, " +
            "(SELECT s.artworkUri FROM songs s INNER JOIN playlist_song_cross_ref ref ON s.id = ref.songId " +
            " WHERE ref.playlistId = p.id ORDER BY ref.position ASC LIMIT 1) AS firstSongArtworkUri " +
            "FROM playlists p " +
            "LEFT JOIN playlist_song_cross_ref ps ON p.id = ps.playlistId " +
            "GROUP BY p.id " +
            "ORDER BY p.dateCreated DESC")
    LiveData<List<PlaylistWithDetails>> getPlaylistsWithDetails();

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    LiveData<Playlist> getPlaylistById(long playlistId);

    @Query("SELECT s.* FROM songs s " +
            "INNER JOIN playlist_song_cross_ref ref ON s.id = ref.songId " +
            "WHERE ref.playlistId = :playlistId " +
            "ORDER BY ref.position ASC, ref.addedAt ASC")
    LiveData<List<Song>> getSongsForPlaylist(long playlistId);

    @Query("SELECT s.* FROM songs s " +
            "INNER JOIN playlist_song_cross_ref ref ON s.id = ref.songId " +
            "WHERE ref.playlistId = :playlistId " +
            "ORDER BY ref.position ASC, ref.addedAt ASC")
    List<Song> getSongsForPlaylistSync(long playlistId);

    @Insert
    long insert(Playlist playlist);

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    void renamePlaylist(long playlistId, String newName);

    @Query("UPDATE playlists SET sortOrder = :sortOrder WHERE id = :playlistId")
    void updatePlaylistSortOrder(long playlistId, int sortOrder);

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    void deletePlaylistById(long playlistId);

    @Delete
    void delete(Playlist playlist);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertCrossRef(PlaylistSongCrossRef crossRef);

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_song_cross_ref WHERE playlistId = :playlistId")
    int getNextPositionForPlaylist(long playlistId);

    @Query("DELETE FROM playlist_song_cross_ref WHERE playlistId = :playlistId AND songId = :songId")
    void removeSongFromPlaylist(long playlistId, long songId);

    @Query("UPDATE playlist_song_cross_ref SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    void updateSongPosition(long playlistId, long songId, int position);

    @Transaction
    default void addSongToPlaylist(long playlistId, long songId, long addedAt) {
        int nextPos = getNextPositionForPlaylist(playlistId);
        insertCrossRef(new PlaylistSongCrossRef(playlistId, songId, nextPos, addedAt));
    }
}
