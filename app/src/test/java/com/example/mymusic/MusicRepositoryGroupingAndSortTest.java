package com.example.mymusic;

import com.example.mymusic.models.AlbumItem;
import com.example.mymusic.models.ArtistItem;
import com.example.mymusic.models.FolderItem;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PreferenceManager;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class MusicRepositoryGroupingAndSortTest {

    private List<Song> sampleSongs() {
        Song s1 = new Song(1, "Zebra", "Beta Artist", "Album One", "/music/pop/z.mp3",
                120_000, 10, "art1", false, 5, 1000, 300, "/music/pop", "pop", 1, 2022, 1000);
        Song s2 = new Song(2, "Alpha", "Alpha Artist", "Album Two", "/music/rock/a.mp3",
                240_000, 20, "art2", true, 12, 2000, 500, "/music/rock", "rock", 2, 2023, 2000);
        Song s3 = new Song(3, "Middle", "Alpha Artist", "Album One", "/music/pop/m.mp3",
                180_000, 10, "art1", false, 1, 500, 100, "/music/pop", "pop", 3, 2022, 1500);
        return Arrays.asList(s1, s2, s3);
    }

    @Test
    public void sortSongs_handlesAllModes() {
        List<Song> songs = sampleSongs();

        assertEquals(2L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_TITLE_ASC).get(0).id);
        assertEquals(1L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_TITLE_DESC).get(0).id);
        assertEquals(2L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_ARTIST_ASC).get(0).id);
        assertEquals(2L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_DATE_ADDED_DESC).get(0).id);
        assertEquals(2L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_DURATION_DESC).get(0).id);
        assertEquals(2L, MusicRepository.sortSongs(songs, PreferenceManager.SORT_PLAY_COUNT_DESC).get(0).id);
    }

    @Test
    public void groupAlbumsArtistsAndFolders_aggregatesAccurately() {
        List<Song> songs = sampleSongs();

        List<AlbumItem> albums = MusicRepository.groupAlbums(songs);
        assertEquals(2, albums.size());
        assertEquals("Album One", albums.get(0).albumName);
        assertEquals(2, albums.get(0).songCount);

        List<ArtistItem> artists = MusicRepository.groupArtists(songs);
        assertEquals(2, artists.size());
        assertEquals("Alpha Artist", artists.get(0).artistName);
        assertEquals(2, artists.get(0).songCount);
        assertEquals(2, artists.get(0).albumCount);

        List<FolderItem> folders = MusicRepository.groupFolders(songs);
        assertEquals(2, folders.size());
        assertEquals("pop", folders.get(0).folderName);
        assertEquals(2, folders.get(0).songCount);
    }
}
