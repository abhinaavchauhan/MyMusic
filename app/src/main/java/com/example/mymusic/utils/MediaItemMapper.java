package com.example.mymusic.utils;

import android.content.ContentUris;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

import com.example.mymusic.models.Song;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts between Song entities and Media3 MediaItem objects with full MediaMetadata
 * for lock-screen, notification, Bluetooth, and Android Auto compatibility.
 */
public final class MediaItemMapper {

    public static final String EXTRA_SONG_ID = "extra_song_id";
    public static final String EXTRA_FILE_PATH = "extra_file_path";

    private MediaItemMapper() {
    }

    public static MediaItem toMediaItem(Song song) {
        Bundle extras = new Bundle();
        extras.putLong(EXTRA_SONG_ID, song.id);
        if (song.data != null) {
            extras.putString(EXTRA_FILE_PATH, song.data);
        }

        Uri artUri = null;
        if (song.artworkUri != null && !song.artworkUri.isEmpty()) {
            artUri = Uri.parse(song.artworkUri);
        }

        MediaMetadata.Builder metadataBuilder = new MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .setDisplayTitle(song.title)
                .setSubtitle(song.artist)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setExtras(extras);

        if (artUri != null) {
            metadataBuilder.setArtworkUri(artUri);
        }
        if (song.trackNumber > 0) {
            metadataBuilder.setTrackNumber(song.trackNumber);
        }
        if (song.year > 0) {
            metadataBuilder.setReleaseYear(song.year);
        }

        Uri playbackUri = song.id > 0
                ? ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id)
                : Uri.fromFile(new File(song.data));

        return new MediaItem.Builder()
                .setMediaId(String.valueOf(song.id))
                .setUri(playbackUri)
                .setMediaMetadata(metadataBuilder.build())
                .build();
    }

    public static List<MediaItem> toMediaItems(List<Song> songs) {
        List<MediaItem> items = new ArrayList<>();
        if (songs == null) return items;
        for (Song song : songs) {
            if (song != null && (song.id > 0 || (song.data != null && !song.data.isEmpty()))) {
                items.add(toMediaItem(song));
            }
        }
        return items;
    }

    public static long extractSongId(MediaItem item) {
        if (item == null) return -1L;
        if (item.mediaMetadata.extras != null && item.mediaMetadata.extras.containsKey(EXTRA_SONG_ID)) {
            return item.mediaMetadata.extras.getLong(EXTRA_SONG_ID, -1L);
        }
        try {
            return Long.parseLong(item.mediaId);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}
