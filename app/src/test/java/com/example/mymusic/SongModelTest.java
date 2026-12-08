package com.example.mymusic;

import com.example.mymusic.models.Song;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

public class SongModelTest {

    @Test
    public void song_equalsAndHashCodeReflectAllPersistedFields() {
        Song base = new Song(1L, "Track", "Artist", "Album", "/a.mp3", 120_000L, 5L, "art");
        Song same = new Song(1L, "Track", "Artist", "Album", "/a.mp3", 120_000L, 5L, "art");
        assertEquals(base, same);
        assertEquals(base.hashCode(), same.hashCode());
        assertFalse(base.isFavorite);

        same.isFavorite = true;
        assertNotEquals(base, same);

        same.isFavorite = false;
        same.playCount = 3;
        assertNotEquals(base, same);
    }
}
