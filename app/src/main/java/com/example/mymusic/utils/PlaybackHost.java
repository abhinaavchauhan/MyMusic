package com.example.mymusic.utils;

import androidx.annotation.Nullable;
import androidx.media3.session.MediaController;

import com.example.mymusic.models.Song;

/**
 * Contract implemented by MainActivity allowing Fragments and BottomSheets to interact
 * cleanly with MediaController, navigation, dialogs, and theme updates.
 */
public interface PlaybackHost {

    @Nullable
    MediaController getPlaybackController();

    void switchBottomTab(int navItemId);

    void navigateBack();

    void openEqualizer();

    void openCollectionDetail(int mode, long id, String title, String subtitle, String extraKey);

    void openAddToPlaylist(Song song);

    void openSongInfo(Song song);

    void shareSong(Song song);

    void playNextInQueue(Song song);

    void requestRescanLibrary();

    void requestAudioOrNotificationPermissions();

    void applyThemeAndRecreate();

    void showCreatePlaylistDialog(@Nullable Long attachSongId);
}
