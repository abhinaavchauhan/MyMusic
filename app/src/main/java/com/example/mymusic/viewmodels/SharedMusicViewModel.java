package com.example.mymusic.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mymusic.models.Playlist;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.models.SearchHistoryItem;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PreferenceManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared Activity-scoped ViewModel coordinating library state, playlists, search,
 * favorites, playback queue requests, and user preferences.
 */
public class SharedMusicViewModel extends AndroidViewModel {

    public static final class PlaybackRequest {
        public final List<Song> queue;
        public final int startIndex;
        public final boolean shuffle;
        public final long startPositionMs;
        public final boolean autoPlay;

        public PlaybackRequest(List<Song> queue, int startIndex, boolean shuffle, long startPositionMs, boolean autoPlay) {
            this.queue = queue != null ? new ArrayList<>(queue) : new ArrayList<>();
            this.startIndex = Math.max(0, startIndex);
            this.shuffle = shuffle;
            this.startPositionMs = Math.max(0L, startPositionMs);
            this.autoPlay = autoPlay;
        }
    }

    private final MusicRepository repository;
    private final PreferenceManager preferenceManager;

    private final LiveData<List<Song>> allLocalSongs;
    private final LiveData<List<Song>> favoriteSongs;
    private final LiveData<List<Song>> recentlyPlayedSongs;
    private final LiveData<List<Song>> mostPlayedSongs;
    private final LiveData<List<Song>> recentlyAddedSongs;
    private final LiveData<List<Song>> downloadFolderSongs;
    private final LiveData<List<PlaylistWithDetails>> playlistsWithDetails;
    private final LiveData<List<SearchHistoryItem>> recentSearches;

    private final MutableLiveData<Song> currentPlayingSong = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isPlaying = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isScanning = new MutableLiveData<>(false);
    private final MutableLiveData<String> statusMessage = new MutableLiveData<>();
    private final MutableLiveData<PlaybackRequest> playbackRequest = new MutableLiveData<>();
    private final MutableLiveData<Integer> sortOrderLiveData = new MutableLiveData<>();

    private final MediatorLiveData<List<Song>> searchResults = new MediatorLiveData<>();
    private LiveData<List<Song>> activeSearchSource;

    public SharedMusicViewModel(@NonNull Application application) {
        super(application);
        this.repository = new MusicRepository(application);
        this.preferenceManager = new PreferenceManager(application);

        this.allLocalSongs = repository.getAllSongsFromDb();
        this.favoriteSongs = repository.getFavoriteSongs();
        this.recentlyPlayedSongs = repository.getRecentlyPlayedSongs(25);
        this.mostPlayedSongs = repository.getMostPlayedSongs(25);
        this.recentlyAddedSongs = repository.getRecentlyAddedSongs(25);
        this.downloadFolderSongs = repository.getDownloadFolderSongs();
        this.playlistsWithDetails = repository.getPlaylistsWithDetails();
        this.recentSearches = repository.getRecentSearches();
        this.sortOrderLiveData.setValue(preferenceManager.getSongSortOrder());

        // Keep currentPlayingSong metadata (like isFavorite/playCount) synced with DB updates
        searchResults.setValue(new ArrayList<>());
    }

    public PreferenceManager getPreferenceManager() {
        return preferenceManager;
    }

    public void loadLocalMusic() {
        Boolean scanning = isScanning.getValue();
        if (scanning != null && scanning) return;
        isScanning.postValue(true);
        repository.syncLocalAudioLibrary(new MusicRepository.ScanCallback() {
            @Override
            public void onComplete(int totalSongs) {
                isScanning.postValue(false);
                statusMessage.postValue("Library synced: " + totalSongs + " tracks");
            }

            @Override
            public void onError(Exception e) {
                isScanning.postValue(false);
                statusMessage.postValue("Unable to scan storage: " + e.getMessage());
            }
        });
    }

    public LiveData<List<Song>> getAllLocalSongs() {
        return allLocalSongs;
    }

    public LiveData<List<Song>> getFavoriteSongs() {
        return favoriteSongs;
    }

    public LiveData<List<Song>> getRecentlyPlayedSongs() {
        return recentlyPlayedSongs;
    }

    public LiveData<List<Song>> getMostPlayedSongs() {
        return mostPlayedSongs;
    }

    public LiveData<List<Song>> getRecentlyAddedSongs() {
        return recentlyAddedSongs;
    }

    public LiveData<List<Song>> getDownloadFolderSongs() {
        return downloadFolderSongs;
    }

    public LiveData<List<Song>> getSongsByAlbum(long albumId) {
        return repository.getSongsByAlbum(albumId);
    }

    public LiveData<List<Song>> getSongsByArtist(String artist) {
        return repository.getSongsByArtist(artist);
    }

    public LiveData<List<Song>> getSongsByFolder(String folderPath) {
        return repository.getSongsByFolder(folderPath);
    }

    public LiveData<List<PlaylistWithDetails>> getPlaylistsWithDetails() {
        return playlistsWithDetails;
    }

    public LiveData<Playlist> getPlaylistById(long playlistId) {
        return repository.getPlaylistById(playlistId);
    }

    public LiveData<List<Song>> getSongsForPlaylist(long playlistId) {
        return repository.getSongsForPlaylist(playlistId);
    }

    public LiveData<List<SearchHistoryItem>> getRecentSearches() {
        return recentSearches;
    }

    public LiveData<List<Song>> getSearchResults() {
        return searchResults;
    }

    public void setSearchQuery(String query) {
        if (activeSearchSource != null) {
            searchResults.removeSource(activeSearchSource);
            activeSearchSource = null;
        }
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            searchResults.setValue(new ArrayList<>());
            return;
        }
        activeSearchSource = repository.searchSongs(trimmed);
        searchResults.addSource(activeSearchSource, searchResults::setValue);
    }

    public void saveSearchQuery(String query) {
        repository.saveSearchQuery(query);
    }

    public void deleteSearchQuery(String query) {
        repository.deleteSearchQuery(query);
    }

    public void clearSearchHistory() {
        repository.clearSearchHistory();
    }

    public LiveData<Song> getCurrentPlayingSong() {
        return currentPlayingSong;
    }

    public void setCurrentPlayingSong(Song song) {
        currentPlayingSong.setValue(song);
    }

    public void playSong(Song song) {
        if (song == null) return;
        List<Song> all = allLocalSongs.getValue();
        if (all != null && !all.isEmpty()) {
            List<Song> sorted = MusicRepository.sortSongs(all, getSongSortOrder());
            int index = 0;
            for (int i = 0; i < sorted.size(); i++) {
                if (sorted.get(i).id == song.id) {
                    index = i;
                    break;
                }
            }
            playQueue(sorted, index, preferenceManager.isShuffleEnabled());
        } else {
            List<Song> single = new ArrayList<>();
            single.add(song);
            playQueue(single, 0, false);
        }
    }

    public void playQueue(List<Song> queue, int startIndex, boolean shuffle) {
        if (queue == null || queue.isEmpty()) return;
        int safeIndex = Math.max(0, Math.min(startIndex, queue.size() - 1));
        Song target = queue.get(safeIndex);
        currentPlayingSong.setValue(target);
        playbackRequest.setValue(new PlaybackRequest(queue, safeIndex, shuffle, 0L, true));
    }

    public void restoreLastPlaybackIfNeeded(List<Song> songs) {
        if (currentPlayingSong.getValue() != null || songs == null || songs.isEmpty()) {
            return;
        }
        long lastId = preferenceManager.getLastSongId();
        if (lastId <= 0) return;
        int index = -1;
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).id == lastId) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            Song restored = songs.get(index);
            currentPlayingSong.setValue(restored);
            playbackRequest.setValue(new PlaybackRequest(
                    songs, index, preferenceManager.isShuffleEnabled(),
                    preferenceManager.getLastPositionMs(), false
            ));
        }
    }

    public LiveData<PlaybackRequest> getPlaybackRequest() {
        return playbackRequest;
    }

    public void clearPlaybackRequest() {
        playbackRequest.setValue(null);
    }

    public LiveData<Boolean> getIsPlaying() {
        return isPlaying;
    }

    public void setIsPlaying(boolean playing) {
        isPlaying.setValue(playing);
    }

    public LiveData<Boolean> getIsScanning() {
        return isScanning;
    }

    public LiveData<String> getStatusMessage() {
        return statusMessage;
    }

    public void clearStatusMessage() {
        statusMessage.setValue(null);
    }

    public int getSongSortOrder() {
        Integer value = sortOrderLiveData.getValue();
        return value != null ? value : preferenceManager.getSongSortOrder();
    }

    public LiveData<Integer> getSongSortOrderLiveData() {
        return sortOrderLiveData;
    }

    public void setSongSortOrder(int sortOrder) {
        preferenceManager.setSongSortOrder(sortOrder);
        sortOrderLiveData.setValue(sortOrder);
    }

    public void toggleFavorite(Song song) {
        if (song == null) return;
        boolean newState = !song.isFavorite;
        repository.toggleFavorite(song.id, newState);
        Song current = currentPlayingSong.getValue();
        if (current != null && current.id == song.id) {
            current.isFavorite = newState;
            currentPlayingSong.setValue(current);
        }
    }

    public void createPlaylist(String name) {
        repository.createPlaylist(name, () -> statusMessage.postValue("Playlist \"" + name + "\" created"));
    }

    public void createPlaylistAndAddSong(String name, long songId) {
        repository.createPlaylistAndAddSong(name, songId, () -> statusMessage.postValue("Added to \"" + name + "\""));
    }

    public void renamePlaylist(long playlistId, String newName) {
        repository.renamePlaylist(playlistId, newName);
        statusMessage.postValue("Playlist renamed");
    }

    public void deletePlaylist(long playlistId) {
        repository.deletePlaylist(playlistId);
        statusMessage.postValue("Playlist deleted");
    }

    public void addSongToPlaylist(long playlistId, long songId) {
        repository.addSongToPlaylist(playlistId, songId);
        statusMessage.postValue("Added to playlist");
    }

    public void removeSongFromPlaylist(long playlistId, long songId) {
        repository.removeSongFromPlaylist(playlistId, songId);
        statusMessage.postValue("Removed from playlist");
    }

    public void updatePlaylistSongOrder(long playlistId, List<Song> orderedSongs) {
        repository.updatePlaylistSongOrder(playlistId, orderedSongs);
    }

    public void clearPlaybackHistory() {
        repository.clearPlaybackHistory();
        statusMessage.postValue("Playback history cleared");
    }
}
