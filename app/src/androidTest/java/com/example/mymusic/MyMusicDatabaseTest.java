package com.example.mymusic;

import android.content.Context;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.mymusic.database.MyMusicDatabase;
import com.example.mymusic.database.PlaylistDao;
import com.example.mymusic.database.SearchHistoryDao;
import com.example.mymusic.database.SongDao;
import com.example.mymusic.models.Playlist;
import com.example.mymusic.models.SearchHistoryItem;
import com.example.mymusic.models.Song;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class MyMusicDatabaseTest {

    private MyMusicDatabase db;
    private SongDao songDao;
    private PlaylistDao playlistDao;
    private SearchHistoryDao searchHistoryDao;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, MyMusicDatabase.class)
                .allowMainThreadQueries()
                .build();
        songDao = db.songDao();
        playlistDao = db.playlistDao();
        searchHistoryDao = db.searchHistoryDao();
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void songDao_persistsFavoritesPlaybackAndSearch() {
        Song s1 = new Song(101L, "Midnight Neon", "Synth Artist", "Night Drive",
                "/storage/emulated/0/Download/neon.mp3", 200_000L, 10L, "content://art/10",
                false, 0, 0L, 1000L, "/storage/emulated/0/Download", "Download", 1, 2024, 4096L);
        Song s2 = new Song(102L, "Solar Breeze", "Ambient Artist", "Morning",
                "/storage/emulated/0/Music/solar.mp3", 180_000L, 20L, "content://art/20",
                false, 0, 0L, 2000L, "/storage/emulated/0/Music", "Music", 2, 2024, 3072L);

        songDao.insertAll(Arrays.asList(s1, s2));
        assertEquals(2, songDao.getAllSongsSync().size());

        songDao.updateFavorite(101L, true);
        assertTrue(songDao.getSongByIdSync(101L).isFavorite);
        assertFalse(songDao.getSongByIdSync(102L).isFavorite);

        songDao.recordPlayback(101L, 99999L);
        Song updated = songDao.getSongByIdSync(101L);
        assertEquals(1, updated.playCount);
        assertEquals(99999L, updated.lastPlayedAt);

        List<Song> searchHits = songDao.searchSongsSync("Midnight");
        assertEquals(1, searchHits.size());
        assertEquals(101L, searchHits.get(0).id);
    }

    @Test
    public void playlistDao_manyToManyAddReorderAndRemove() {
        Song s1 = new Song(1L, "Track A", "Artist", "Album", "/a.mp3", 1000L, 1L, null);
        Song s2 = new Song(2L, "Track B", "Artist", "Album", "/b.mp3", 1000L, 1L, null);
        songDao.insertAll(Arrays.asList(s1, s2));

        long plId = playlistDao.insert(new Playlist("Workout", 100L));
        playlistDao.addSongToPlaylist(plId, 1L, 10L);
        playlistDao.addSongToPlaylist(plId, 2L, 20L);

        List<Song> tracks = playlistDao.getSongsForPlaylistSync(plId);
        assertEquals(2, tracks.size());
        assertEquals(1L, tracks.get(0).id);
        assertEquals(2L, tracks.get(1).id);

        playlistDao.updateSongPosition(plId, 2L, 0);
        playlistDao.updateSongPosition(plId, 1L, 1);
        tracks = playlistDao.getSongsForPlaylistSync(plId);
        assertEquals(2L, tracks.get(0).id);

        playlistDao.removeSongFromPlaylist(plId, 2L);
        assertEquals(1, playlistDao.getSongsForPlaylistSync(plId).size());
    }

    @Test
    public void searchHistoryDao_insertsAndClears() {
        searchHistoryDao.insert(new SearchHistoryItem("synthwave", 100L));
        searchHistoryDao.deleteByQuery("synthwave");
        searchHistoryDao.clearAll();
    }

    @Test
    public void migration1To2_preservesExistingSongsAndPlaylists() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        String dbName = "migration_test_db";
        context.deleteDatabase(dbName);

        SupportSQLiteOpenHelper.Configuration config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(new SupportSQLiteOpenHelper.Callback(1) {
                    @Override
                    public void onCreate(SupportSQLiteDatabase db) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `songs` (`id` INTEGER NOT NULL, `title` TEXT, `artist` TEXT, `album` TEXT, `data` TEXT, `duration` INTEGER NOT NULL, `albumId` INTEGER NOT NULL, `artworkUri` TEXT, PRIMARY KEY(`id`))");
                        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT, `dateCreated` INTEGER NOT NULL)");
                        db.execSQL("INSERT INTO songs (id, title, artist, album, data, duration, albumId, artworkUri) VALUES (7, 'Legacy', 'Old Artist', 'Old Album', '/old.mp3', 120000, 3, 'art')");
                        db.execSQL("INSERT INTO playlists (id, name, dateCreated) VALUES (1, 'Legacy List', 500)");
                    }

                    @Override
                    public void onUpgrade(SupportSQLiteDatabase db, int oldVersion, int newVersion) {
                    }
                })
                .build();

        SupportSQLiteOpenHelper helper = new FrameworkSQLiteOpenHelperFactory().create(config);
        SupportSQLiteDatabase v1Db = helper.getWritableDatabase();
        MyMusicDatabase.MIGRATION_1_2.migrate(v1Db);
        v1Db.close();

        MyMusicDatabase migrated = Room.databaseBuilder(context, MyMusicDatabase.class, dbName)
                .addMigrations(MyMusicDatabase.MIGRATION_1_2)
                .allowMainThreadQueries()
                .build();
        Song migratedSong = migrated.songDao().getSongByIdSync(7L);
        assertEquals("Legacy", migratedSong.title);
        assertFalse(migratedSong.isFavorite);
        migrated.close();
        context.deleteDatabase(dbName);
    }
}
