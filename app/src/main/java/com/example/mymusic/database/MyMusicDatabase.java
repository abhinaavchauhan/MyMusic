package com.example.mymusic.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.mymusic.models.Playlist;
import com.example.mymusic.models.PlaylistSongCrossRef;
import com.example.mymusic.models.SearchHistoryItem;
import com.example.mymusic.models.Song;

/**
 * Room database for MyMusic with explicit schema migration from v1 to v2.
 */
@Database(
        entities = {Song.class, Playlist.class, PlaylistSongCrossRef.class, SearchHistoryItem.class},
        version = 2,
        exportSchema = false
)
public abstract class MyMusicDatabase extends RoomDatabase {

    private static volatile MyMusicDatabase INSTANCE;

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE songs ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN lastPlayedAt INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN dateAdded INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN folderPath TEXT");
            database.execSQL("ALTER TABLE songs ADD COLUMN folderName TEXT");
            database.execSQL("ALTER TABLE songs ADD COLUMN trackNumber INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN year INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE songs ADD COLUMN size INTEGER NOT NULL DEFAULT 0");

            database.execSQL("ALTER TABLE playlists ADD COLUMN artworkUri TEXT");
            database.execSQL("ALTER TABLE playlists ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0");

            database.execSQL("CREATE TABLE IF NOT EXISTS `playlist_song_cross_ref` (" +
                    "`playlistId` INTEGER NOT NULL, " +
                    "`songId` INTEGER NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`addedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`playlistId`, `songId`), " +
                    "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                    "FOREIGN KEY(`songId`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)");

            database.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_song_cross_ref_playlistId` ON `playlist_song_cross_ref` (`playlistId`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_song_cross_ref_songId` ON `playlist_song_cross_ref` (`songId`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `search_history` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`query` TEXT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_query` ON `search_history` (`query`)");
        }
    };

    public abstract SongDao songDao();

    public abstract PlaylistDao playlistDao();

    public abstract SearchHistoryDao searchHistoryDao();

    public static MyMusicDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (MyMusicDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    MyMusicDatabase.class,
                                    "music_database"
                            )
                            .addMigrations(MIGRATION_1_2)
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
