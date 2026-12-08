package com.example.mymusic;

import android.content.Context;

import androidx.media3.common.MediaItem;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.mymusic.models.Song;
import com.example.mymusic.utils.MediaItemMapper;
import com.example.mymusic.utils.PreferenceManager;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(AndroidJUnit4.class)
public class MediaItemAndPreferenceTest {

    @Test
    public void mediaItemMapper_preservesMetadataAndSongId() {
        Song song = new Song(42L, "Neon Sky", "Synth", "Horizon",
                "/storage/emulated/0/Music/neon.mp3", 180_000L, 9L, "content://media/external/audio/albumart/9");
        MediaItem item = MediaItemMapper.toMediaItem(song);
        assertEquals("42", item.mediaId);
        assertEquals(42L, MediaItemMapper.extractSongId(item));
        assertNotNull(item.mediaMetadata.title);
        assertEquals("Neon Sky", item.mediaMetadata.title.toString());
        assertEquals("Synth", item.mediaMetadata.artist.toString());
        assertEquals("Horizon", item.mediaMetadata.albumTitle.toString());
    }

    @Test
    public void preferenceManager_persistsThemeSpeedAndEqualizerSettings() {
        Context context = ApplicationProvider.getApplicationContext();
        PreferenceManager prefs = new PreferenceManager(context);

        prefs.setThemeMode(PreferenceManager.THEME_AMOLED);
        assertEquals(PreferenceManager.THEME_AMOLED, prefs.getThemeMode());

        prefs.setPlaybackSpeed(1.5f);
        assertEquals(1.5f, prefs.getPlaybackSpeed(), 0.001f);

        prefs.setEqualizerBandLevels(new short[]{-300, 0, 450});
        short[] loaded = prefs.getEqualizerBandLevels(3);
        assertEquals(-300, loaded[0]);
        assertEquals(0, loaded[1]);
        assertEquals(450, loaded[2]);
    }
}
