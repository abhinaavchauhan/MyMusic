package com.example.mymusic.repositories;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.lifecycle.LiveData;

import com.example.mymusic.database.MyMusicDatabase;
import com.example.mymusic.database.PlaylistDao;
import com.example.mymusic.database.SearchHistoryDao;
import com.example.mymusic.database.SongDao;
import com.example.mymusic.models.AlbumItem;
import com.example.mymusic.models.ArtistItem;
import com.example.mymusic.models.FolderItem;
import com.example.mymusic.models.Playlist;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.models.SearchHistoryItem;
import com.example.mymusic.models.Song;
import com.example.mymusic.utils.PreferenceManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single source of truth coordinating MediaStore scanning and Room persistence.
 */
public class MusicRepository {

    private final SongDao songDao;
    private final PlaylistDao playlistDao;
    private final SearchHistoryDao searchHistoryDao;
    private final Application application;
    private final PreferenceManager preferenceManager;
    private static final ExecutorService executor = Executors.newFixedThreadPool(4);

    public interface ScanCallback {
        void onComplete(int totalSongs);
        void onError(Exception e);
    }

    public MusicRepository(Application application) {
        this.application = application;
        this.preferenceManager = new PreferenceManager(application);
        MyMusicDatabase db = MyMusicDatabase.getDatabase(application);
        this.songDao = db.songDao();
        this.playlistDao = db.playlistDao();
        this.searchHistoryDao = db.searchHistoryDao();
    }

    public LiveData<List<Song>> getAllSongsFromDb() {
        return songDao.getAllSongs();
    }

    public LiveData<List<Song>> getFavoriteSongs() {
        return songDao.getFavoriteSongs();
    }

    public LiveData<List<Song>> getRecentlyPlayedSongs(int limit) {
        return songDao.getRecentlyPlayedSongs(limit);
    }

    public LiveData<List<Song>> getMostPlayedSongs(int limit) {
        return songDao.getMostPlayedSongs(limit);
    }

    public LiveData<List<Song>> getRecentlyAddedSongs(int limit) {
        return songDao.getRecentlyAddedSongs(limit);
    }

    public LiveData<List<Song>> getSongsByAlbum(long albumId) {
        return songDao.getSongsByAlbum(albumId);
    }

    public LiveData<List<Song>> getSongsByArtist(String artist) {
        return songDao.getSongsByArtist(artist);
    }

    public LiveData<List<Song>> getSongsByFolder(String folderPath) {
        return songDao.getSongsByFolder(folderPath);
    }

    public LiveData<List<Song>> getDownloadFolderSongs() {
        return songDao.getDownloadFolderSongs();
    }

    public LiveData<List<Song>> searchSongs(String query) {
        return songDao.searchSongs(query);
    }

    public LiveData<List<Playlist>> getAllPlaylists() {
        return playlistDao.getAllPlaylists();
    }

    public LiveData<List<PlaylistWithDetails>> getPlaylistsWithDetails() {
        return playlistDao.getPlaylistsWithDetails();
    }

    public LiveData<Playlist> getPlaylistById(long playlistId) {
        return playlistDao.getPlaylistById(playlistId);
    }

    public LiveData<List<Song>> getSongsForPlaylist(long playlistId) {
        return playlistDao.getSongsForPlaylist(playlistId);
    }

    public LiveData<List<SearchHistoryItem>> getRecentSearches() {
        return searchHistoryDao.getRecentSearches();
    }

    public void toggleFavorite(long songId, boolean newFavorite) {
        executor.execute(() -> songDao.updateFavorite(songId, newFavorite));
    }

    public void recordPlayback(long songId) {
        executor.execute(() -> songDao.recordPlayback(songId, System.currentTimeMillis()));
    }

    public void clearPlaybackHistory() {
        executor.execute(songDao::clearPlaybackHistory);
    }

    private static final int MAX_PLAYLIST_NAME_LENGTH = 100;
    private static final int MAX_SEARCH_QUERY_LENGTH = 120;

    public static String sanitizeInputString(String raw, int maxLength, String fallback) {
        if (raw == null) {
            return fallback;
        }
        String cleaned = raw.replaceAll("[\\p{Cntrl}]", "").trim();
        if (cleaned.isEmpty()) {
            return fallback;
        }
        if (cleaned.length() > maxLength) {
            cleaned = cleaned.substring(0, maxLength).trim();
        }
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    public void createPlaylist(String name, Runnable onDone) {
        executor.execute(() -> {
            String safeName = sanitizeInputString(name, MAX_PLAYLIST_NAME_LENGTH, null);
            if (safeName != null) {
                playlistDao.insert(new Playlist(safeName, System.currentTimeMillis()));
            }
            if (onDone != null) {
                onDone.run();
            }
        });
    }

    public void createPlaylistAndAddSong(String name, long songId, Runnable onDone) {
        executor.execute(() -> {
            String safeName = sanitizeInputString(name, MAX_PLAYLIST_NAME_LENGTH, null);
            if (safeName != null) {
                long newId = playlistDao.insert(new Playlist(safeName, System.currentTimeMillis()));
                if (newId > 0) {
                    playlistDao.addSongToPlaylist(newId, songId, System.currentTimeMillis());
                }
            }
            if (onDone != null) {
                onDone.run();
            }
        });
    }

    public void renamePlaylist(long playlistId, String newName) {
        executor.execute(() -> {
            String safeName = sanitizeInputString(newName, MAX_PLAYLIST_NAME_LENGTH, null);
            if (safeName != null) {
                playlistDao.renamePlaylist(playlistId, safeName);
            }
        });
    }

    public void deletePlaylist(long playlistId) {
        executor.execute(() -> playlistDao.deletePlaylistById(playlistId));
    }

    public void addSongToPlaylist(long playlistId, long songId) {
        executor.execute(() -> playlistDao.addSongToPlaylist(playlistId, songId, System.currentTimeMillis()));
    }

    public void removeSongFromPlaylist(long playlistId, long songId) {
        executor.execute(() -> playlistDao.removeSongFromPlaylist(playlistId, songId));
    }

    public void updatePlaylistSongOrder(long playlistId, List<Song> orderedSongs) {
        executor.execute(() -> {
            if (orderedSongs == null) return;
            for (int i = 0; i < orderedSongs.size(); i++) {
                playlistDao.updateSongPosition(playlistId, orderedSongs.get(i).id, i);
            }
        });
    }

    public void saveSearchQuery(String query) {
        String safeQuery = sanitizeInputString(query, MAX_SEARCH_QUERY_LENGTH, null);
        if (safeQuery == null) return;
        executor.execute(() -> searchHistoryDao.insert(new SearchHistoryItem(safeQuery, System.currentTimeMillis())));
    }

    public void deleteSearchQuery(String query) {
        if (query == null) return;
        String safeQuery = sanitizeInputString(query, MAX_SEARCH_QUERY_LENGTH, "");
        executor.execute(() -> searchHistoryDao.deleteByQuery(safeQuery));
    }

    public void clearSearchHistory() {
        executor.execute(searchHistoryDao::clearAll);
    }

    /**
     * Scans device MediaStore audio files and incrementally syncs them into Room,
     * preserving existing favorite flags, play counts, and lastPlayedAt timestamps.
     */
    public void syncLocalAudioLibrary(ScanCallback callback) {
        executor.execute(() -> {
            try {
                List<Song> scanned = getLocalAudioFiles();
                List<Song> existing = songDao.getAllSongsSync();
                Map<Long, Song> existingById = new HashMap<>();
                for (Song s : existing) {
                    existingById.put(s.id, s);
                }

                List<Song> toUpsert = new ArrayList<>();
                Set<Long> activeIds = new HashSet<>(scanned.size());
                for (Song fresh : scanned) {
                    activeIds.add(fresh.id);
                    Song prev = existingById.get(fresh.id);
                    if (prev != null) {
                        fresh.isFavorite = prev.isFavorite;
                        fresh.playCount = prev.playCount;
                        fresh.lastPlayedAt = prev.lastPlayedAt;
                        if (!fresh.equals(prev)) {
                            toUpsert.add(fresh);
                        }
                    } else {
                        toUpsert.add(fresh);
                    }
                }

                if (!toUpsert.isEmpty()) {
                    songDao.insertAll(toUpsert);
                }

                List<Long> removedIds = new ArrayList<>();
                for (Song old : existing) {
                    if (!activeIds.contains(old.id)) {
                        removedIds.add(old.id);
                    }
                }
                if (!removedIds.isEmpty()) {
                    songDao.deleteByIds(removedIds);
                }

                preferenceManager.setLastScanTime(System.currentTimeMillis());
                if (callback != null) {
                    callback.onComplete(scanned.size());
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e);
                }
            }
        });
    }

    /**
     * Scans device storage via MediaStore for local music files.
     */
    public List<Song> getLocalAudioFiles() {
        List<Song> songList = new ArrayList<>();
        ContentResolver contentResolver = application.getContentResolver();
        Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.SIZE
        };

        StringBuilder selectionBuilder = new StringBuilder()
                .append("(")
                .append(MediaStore.Audio.Media.IS_MUSIC).append(" != 0 OR (")
                .append(MediaStore.Audio.Media.IS_RINGTONE).append(" = 0 AND ")
                .append(MediaStore.Audio.Media.IS_ALARM).append(" = 0 AND ")
                .append(MediaStore.Audio.Media.IS_NOTIFICATION).append(" = 0 AND ")
                .append(MediaStore.Audio.Media.SIZE).append(" >= 32768))")
                .append(" AND (")
                .append(MediaStore.Audio.Media.DURATION).append(" > 0 OR ")
                .append(MediaStore.Audio.Media.SIZE).append(" >= 32768)");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selectionBuilder.append(" AND ").append(MediaStore.Audio.Media.IS_PENDING).append(" = 0");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            selectionBuilder.append(" AND ").append(MediaStore.Audio.Media.IS_TRASHED).append(" = 0");
        }
        String selection = selectionBuilder.toString();
        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";

        try (Cursor cursor = contentResolver.query(uri, projection, selection, null, sortOrder)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA);
                int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                int albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
                int dateAddedColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED);
                int trackColumn = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK);
                int yearColumn = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR);
                int sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE);

                Uri artworkBaseUri = Uri.parse("content://media/external/audio/albumart");

                do {
                    long id = cursor.getLong(idColumn);
                    String title = safeString(cursor.getString(titleColumn), "Unknown Title");
                    String artist = safeString(cursor.getString(artistColumn), "Unknown Artist");
                    String album = safeString(cursor.getString(albumColumn), "Unknown Album");
                    String data = dataColumn >= 0 ? cursor.getString(dataColumn) : null;
                    long duration = cursor.getLong(durationColumn);
                    long albumId = cursor.getLong(albumIdColumn);
                    long dateAdded = dateAddedColumn >= 0 ? cursor.getLong(dateAddedColumn) : 0L;
                    int trackNumber = trackColumn >= 0 ? cursor.getInt(trackColumn) : 0;
                    int year = yearColumn >= 0 ? cursor.getInt(yearColumn) : 0;
                    long size = sizeColumn >= 0 ? cursor.getLong(sizeColumn) : 0L;

                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        if (data == null || data.isEmpty() || !new File(data).exists()) {
                            continue;
                        }
                    } else if ((data == null || data.isEmpty()) && size <= 0) {
                        continue;
                    }

                    String folderPath = "";
                    String folderName = "Internal Storage";
                    if (data != null && !data.isEmpty()) {
                        File parent = new File(data).getParentFile();
                        if (parent != null) {
                            folderPath = parent.getAbsolutePath();
                            if (!parent.getName().isEmpty()) {
                                folderName = parent.getName();
                            }
                        }
                    } else {
                        data = "";
                    }

                    String artworkUriStr = albumId > 0
                            ? ContentUris.withAppendedId(artworkBaseUri, albumId).toString()
                            : "";

                    songList.add(new Song(
                            id, title, artist, album, data, duration, albumId, artworkUriStr,
                            false, 0, 0L, dateAdded, folderPath, folderName, trackNumber, year, size
                    ));
                } while (cursor.moveToNext());
            }
        }
        return songList;
    }

    private static String safeString(String value, String fallback) {
        if (value == null || value.trim().isEmpty() || "<unknown>".equalsIgnoreCase(value.trim())) {
            return fallback;
        }
        return value.trim();
    }

    /**
     * Returns a sorted copy of the supplied song list according to PreferenceManager sort constants.
     */
    public static List<Song> sortSongs(List<Song> input, int sortOrder) {
        if (input == null) {
            return new ArrayList<>();
        }
        List<Song> copy = new ArrayList<>(input);
        Comparator<Song> comparator;
        switch (sortOrder) {
            case PreferenceManager.SORT_TITLE_DESC:
                comparator = (a, b) -> safeCompareIgnoreCase(b.title, a.title);
                break;
            case PreferenceManager.SORT_ARTIST_ASC:
                comparator = (a, b) -> {
                    int cmp = safeCompareIgnoreCase(a.artist, b.artist);
                    return cmp != 0 ? cmp : safeCompareIgnoreCase(a.title, b.title);
                };
                break;
            case PreferenceManager.SORT_DATE_ADDED_DESC:
                comparator = (a, b) -> Long.compare(b.dateAdded, a.dateAdded);
                break;
            case PreferenceManager.SORT_DURATION_DESC:
                comparator = (a, b) -> Long.compare(b.duration, a.duration);
                break;
            case PreferenceManager.SORT_PLAY_COUNT_DESC:
                comparator = (a, b) -> {
                    int cmp = Integer.compare(b.playCount, a.playCount);
                    return cmp != 0 ? cmp : Long.compare(b.lastPlayedAt, a.lastPlayedAt);
                };
                break;
            case PreferenceManager.SORT_TITLE_ASC:
            default:
                comparator = (a, b) -> safeCompareIgnoreCase(a.title, b.title);
                break;
        }
        Collections.sort(copy, comparator);
        return copy;
    }

    /**
     * Groups a list of songs into sorted AlbumItem summaries.
     */
    public static List<AlbumItem> groupAlbums(List<Song> songs) {
        if (songs == null) return new ArrayList<>();
        Map<Long, List<Song>> byAlbum = new LinkedHashMap<>();
        for (Song song : songs) {
            byAlbum.computeIfAbsent(song.albumId, k -> new ArrayList<>()).add(song);
        }
        List<AlbumItem> result = new ArrayList<>(byAlbum.size());
        for (Map.Entry<Long, List<Song>> entry : byAlbum.entrySet()) {
            List<Song> tracks = entry.getValue();
            Song first = tracks.get(0);
            result.add(new AlbumItem(entry.getKey(), first.album, first.artist, first.artworkUri, tracks.size()));
        }
        result.sort((a, b) -> safeCompareIgnoreCase(a.albumName, b.albumName));
        return result;
    }

    /**
     * Groups a list of songs into sorted ArtistItem summaries.
     */
    public static List<ArtistItem> groupArtists(List<Song> songs) {
        if (songs == null) return new ArrayList<>();
        Map<String, List<Song>> byArtist = new LinkedHashMap<>();
        for (Song song : songs) {
            String key = song.artist != null ? song.artist : "Unknown Artist";
            byArtist.computeIfAbsent(key, k -> new ArrayList<>()).add(song);
        }
        List<ArtistItem> result = new ArrayList<>(byArtist.size());
        for (Map.Entry<String, List<Song>> entry : byArtist.entrySet()) {
            List<Song> tracks = entry.getValue();
            Set<Long> albumIds = new HashSet<>();
            for (Song s : tracks) {
                albumIds.add(s.albumId);
            }
            result.add(new ArtistItem(entry.getKey(), tracks.size(), albumIds.size(), tracks.get(0).artworkUri));
        }
        result.sort((a, b) -> safeCompareIgnoreCase(a.artistName, b.artistName));
        return result;
    }

    /**
     * Groups a list of songs into sorted FolderItem summaries.
     */
    public static List<FolderItem> groupFolders(List<Song> songs) {
        if (songs == null) return new ArrayList<>();
        Map<String, List<Song>> byFolder = new LinkedHashMap<>();
        for (Song song : songs) {
            String path = song.folderPath != null ? song.folderPath : "";
            byFolder.computeIfAbsent(path, k -> new ArrayList<>()).add(song);
        }
        List<FolderItem> result = new ArrayList<>(byFolder.size());
        for (Map.Entry<String, List<Song>> entry : byFolder.entrySet()) {
            List<Song> tracks = entry.getValue();
            String name = tracks.get(0).folderName;
            if (name == null || name.isEmpty()) {
                name = "Storage";
            }
            result.add(new FolderItem(entry.getKey(), name, tracks.size()));
        }
        result.sort((a, b) -> safeCompareIgnoreCase(a.folderName, b.folderName));
        return result;
    }

    private static int safeCompareIgnoreCase(String a, String b) {
        String sa = a == null ? "" : a;
        String sb = b == null ? "" : b;
        return sa.compareToIgnoreCase(sb);
    }
}
