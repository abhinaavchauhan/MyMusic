package com.example.mymusic.utils;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.PopupMenu;

import androidx.annotation.Nullable;

import com.example.mymusic.models.Song;
import com.example.mymusic.viewmodels.SharedMusicViewModel;

/**
 * Shared UI helpers for track context menus, sharing, and sorting dialogs.
 */
public final class SongActionsHelper {

    private SongActionsHelper() {
    }

    public static void showSongOptionsMenu(
            Context context,
            View anchor,
            Song song,
            SharedMusicViewModel viewModel,
            @Nullable PlaybackHost host,
            @Nullable Long playlistIdForRemoval) {
        PopupMenu popup = new PopupMenu(context, anchor);
        popup.getMenu().add(0, 1, 0, "Play Next");
        popup.getMenu().add(0, 2, 1, song.isFavorite ? "Remove from Liked" : "Add to Liked");
        popup.getMenu().add(0, 3, 2, "Add to Playlist");
        popup.getMenu().add(0, 4, 3, "Song Info");
        popup.getMenu().add(0, 5, 4, "Share");
        if (playlistIdForRemoval != null && playlistIdForRemoval > 0) {
            popup.getMenu().add(0, 6, 5, "Remove from Playlist");
        }

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1 && host != null) {
                host.playNextInQueue(song);
                return true;
            } else if (id == 2) {
                viewModel.toggleFavorite(song);
                return true;
            } else if (id == 3 && host != null) {
                host.openAddToPlaylist(song);
                return true;
            } else if (id == 4 && host != null) {
                host.openSongInfo(song);
                return true;
            } else if (id == 5 && host != null) {
                host.shareSong(song);
                return true;
            } else if (id == 6 && playlistIdForRemoval != null) {
                viewModel.removeSongFromPlaylist(playlistIdForRemoval, song.id);
                return true;
            }
            return false;
        });
        popup.show();
    }

    public static void shareSongText(Context context, Song song) {
        if (song == null) return;
        String text = "Listening to \"" + song.title + "\" by " + song.artist
                + " (" + song.album + ", " + TimeUtils.formatDuration(song.duration) + ") on MyMusic";
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, song.title + " - " + song.artist);
        intent.putExtra(Intent.EXTRA_TEXT, text);
        context.startActivity(Intent.createChooser(intent, "Share Track"));
    }

    public static void showSortDialog(Context context, SharedMusicViewModel viewModel) {
        String[] labels = {
                "Title (A - Z)",
                "Title (Z - A)",
                "Artist (A - Z)",
                "Recently Added",
                "Duration (Longest)",
                "Most Played"
        };
        int current = viewModel.getSongSortOrder();
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                .setTitle("Sort Songs By")
                .setSingleChoiceItems(labels, current, (dialog, which) -> {
                    viewModel.setSongSortOrder(which);
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
