package com.example.mymusic.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Centralized SharedPreferences manager for theme, playback state, sorting, equalizer, and settings.
 */
public class PreferenceManager {

    private static final String PREFS_NAME = "mymusic_prefs";

    public static final int THEME_DARK_NEON = 0;
    public static final int THEME_AMOLED = 1;
    public static final int THEME_LIGHT = 2;

    public static final int SORT_TITLE_ASC = 0;
    public static final int SORT_TITLE_DESC = 1;
    public static final int SORT_ARTIST_ASC = 2;
    public static final int SORT_DATE_ADDED_DESC = 3;
    public static final int SORT_DURATION_DESC = 4;
    public static final int SORT_PLAY_COUNT_DESC = 5;

    public static final int PLAYLIST_SORT_CUSTOM = 0;
    public static final int PLAYLIST_SORT_TITLE = 1;
    public static final int PLAYLIST_SORT_DATE_DESC = 2;

    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_PROFILE_NAME = "profile_name";
    private static final String KEY_LAST_SONG_ID = "last_song_id";
    private static final String KEY_LAST_POSITION_MS = "last_position_ms";
    private static final String KEY_SHUFFLE_ENABLED = "shuffle_enabled";
    private static final String KEY_REPEAT_MODE = "repeat_mode";
    private static final String KEY_PLAYBACK_SPEED = "playback_speed";
    private static final String KEY_SONG_SORT_ORDER = "song_sort_order";
    private static final String KEY_PLAYLIST_SORT_ORDER = "playlist_sort_order";
    private static final String KEY_EQ_ENABLED = "eq_enabled";
    private static final String KEY_EQ_PRESET = "eq_preset";
    private static final String KEY_EQ_BAND_LEVELS = "eq_band_levels";
    private static final String KEY_BASS_BOOST_STRENGTH = "bass_boost_strength";
    private static final String KEY_VIRTUALIZER_STRENGTH = "virtualizer_strength";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";
    private static final String KEY_VISUALIZER_ENABLED = "visualizer_enabled";
    private static final String KEY_LAST_SCAN_TIME = "last_scan_time";

    private final SharedPreferences prefs;

    public PreferenceManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getThemeMode() {
        return prefs.getInt(KEY_THEME_MODE, THEME_DARK_NEON);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
    }

    public String getProfileName() {
        return prefs.getString(KEY_PROFILE_NAME, "Music Lover");
    }

    public void setProfileName(String name) {
        String sanitized = com.example.mymusic.repositories.MusicRepository
                .sanitizeInputString(name, 40, "Music Lover");
        prefs.edit().putString(KEY_PROFILE_NAME, sanitized).apply();
    }

    public long getLastSongId() {
        return prefs.getLong(KEY_LAST_SONG_ID, -1L);
    }

    public void setLastSongId(long songId) {
        prefs.edit().putLong(KEY_LAST_SONG_ID, songId).apply();
    }

    public long getLastPositionMs() {
        return prefs.getLong(KEY_LAST_POSITION_MS, 0L);
    }

    public void setLastPositionMs(long positionMs) {
        prefs.edit().putLong(KEY_LAST_POSITION_MS, Math.max(0L, positionMs)).apply();
    }

    public boolean isShuffleEnabled() {
        return prefs.getBoolean(KEY_SHUFFLE_ENABLED, false);
    }

    public void setShuffleEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SHUFFLE_ENABLED, enabled).apply();
    }

    public int getRepeatMode() {
        return prefs.getInt(KEY_REPEAT_MODE, 0);
    }

    public void setRepeatMode(int repeatMode) {
        prefs.edit().putInt(KEY_REPEAT_MODE, repeatMode).apply();
    }

    public float getPlaybackSpeed() {
        return prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f);
    }

    public void setPlaybackSpeed(float speed) {
        float clamped = Math.max(0.5f, Math.min(2.0f, speed));
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, clamped).apply();
    }

    public int getSongSortOrder() {
        return prefs.getInt(KEY_SONG_SORT_ORDER, SORT_TITLE_ASC);
    }

    public void setSongSortOrder(int sortOrder) {
        prefs.edit().putInt(KEY_SONG_SORT_ORDER, sortOrder).apply();
    }

    public int getPlaylistSortOrder() {
        return prefs.getInt(KEY_PLAYLIST_SORT_ORDER, PLAYLIST_SORT_CUSTOM);
    }

    public void setPlaylistSortOrder(int sortOrder) {
        prefs.edit().putInt(KEY_PLAYLIST_SORT_ORDER, sortOrder).apply();
    }

    public boolean isEqualizerEnabled() {
        return prefs.getBoolean(KEY_EQ_ENABLED, false);
    }

    public void setEqualizerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply();
    }

    public int getEqualizerPreset() {
        return prefs.getInt(KEY_EQ_PRESET, -1);
    }

    public void setEqualizerPreset(int preset) {
        prefs.edit().putInt(KEY_EQ_PRESET, preset).apply();
    }

    public short[] getEqualizerBandLevels(int bandCount) {
        String raw = prefs.getString(KEY_EQ_BAND_LEVELS, "");
        short[] result = new short[bandCount];
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        String[] parts = raw.split(",");
        for (int i = 0; i < Math.min(parts.length, bandCount); i++) {
            try {
                result[i] = Short.parseShort(parts[i].trim());
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }

    public void setEqualizerBandLevels(short[] levels) {
        if (levels == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < levels.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(levels[i]);
        }
        prefs.edit().putString(KEY_EQ_BAND_LEVELS, sb.toString()).apply();
    }

    public short getBassBoostStrength() {
        return (short) prefs.getInt(KEY_BASS_BOOST_STRENGTH, 0);
    }

    public void setBassBoostStrength(short strength) {
        prefs.edit().putInt(KEY_BASS_BOOST_STRENGTH, Math.max(0, Math.min(1000, strength))).apply();
    }

    public short getVirtualizerStrength() {
        return (short) prefs.getInt(KEY_VIRTUALIZER_STRENGTH, 0);
    }

    public void setVirtualizerStrength(short strength) {
        prefs.edit().putInt(KEY_VIRTUALIZER_STRENGTH, Math.max(0, Math.min(1000, strength))).apply();
    }

    public boolean isNotificationsEnabled() {
        return prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
    }

    public boolean isVisualizerEnabled() {
        return prefs.getBoolean(KEY_VISUALIZER_ENABLED, true);
    }

    public void setVisualizerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VISUALIZER_ENABLED, enabled).apply();
    }

    public long getLastScanTime() {
        return prefs.getLong(KEY_LAST_SCAN_TIME, 0L);
    }

    public void setLastScanTime(long timestamp) {
        prefs.edit().putLong(KEY_LAST_SCAN_TIME, timestamp).apply();
    }
}
