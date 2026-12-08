# MyMusic

An offline-first Android music player (`com.example.mymusic`) built in Java with **Media3 (ExoPlayer)**, **MotionLayout**, **Room**, **Glide**, and **Android Palette**, featuring Dark Neon, Pure AMOLED, and Light themes.

---

## Tech Stack & Configuration

- **Language:** Java (Java 17 compatibility)
- **Android Gradle Plugin:** `8.3.2`
- **SDK Levels:** `minSdk 26` · `compileSdk 34` · `targetSdk 34`
- **View Binding:** Enabled
- **Key Dependencies (`app/build.gradle`):**
  - `androidx.media3:media3-exoplayer`, `media3-exoplayer-dash`, `media3-ui`, `media3-session` (`1.3.0`)
  - `androidx.room:room-runtime` & `room-compiler` (`2.6.1`)
  - `com.google.android.material:material` (`1.11.0`)
  - `androidx.constraintlayout:constraintlayout` (`2.1.4`)
  - `androidx.lifecycle:lifecycle-viewmodel` & `lifecycle-livedata` (`2.7.0`)
  - `com.github.bumptech.glide:glide` (`4.16.0`)
  - `androidx.palette:palette` (`1.0.0`)
  - `com.airbnb.android:lottie` (`6.3.0`)

---

## Implemented Features

### 1. Home Screen (`HomeFragment`)
- Dynamic time-of-day greeting (`TimeUtils.getGreeting()`) and editable user display name (`PreferenceManager`).
- Quick shortcuts to **Search**, **Equalizer**, and **Library & Playback Status**.
- Dynamic category filter chips (`All`, `Liked`, `Recent`, `Top Played`, `Under 3 min`, `4+ min`) and song sort order dialog.
- Featured track banner with artwork, **Play Now**, and **Shuffle** actions.
- Quick access cards for **Liked** tracks and **Playlists** with live counts.
- Horizontal carousels backed by local library data: **Recently Played**, **Most Played**, **Recently Added**, **Albums**, **Artists**, and **Your Playlists**.
- Empty state with one-tap **Scan Music Library** action.

### 2. Real-Time Search (`SearchFragment`)
- Debounced search (250 ms) backed by `SongDao.searchSongs` across track title, artist, and album.
- Filter chips (`All`, `Songs`, `Artists`, `Albums`).
- Persisted Room search history (`SearchHistoryItem` / `SearchHistoryDao`) with tap-to-search, individual removal, and **Clear All**.
- Quick artist suggestion chips, loading indicator, and empty-results state.

### 3. Expandable MotionLayout Player (`MainActivity`, `activity_main.xml`, `activity_main_scene.xml`)
- Smooth `MotionLayout` transition between floating mini-player and full-screen Now Playing view, with edge-to-edge system bar inset handling.
- Dynamic album-art color extraction via `Palette`, tinting the play/pause FAB, waveform progress bar, visualizer gradient, and ambient background gradient.
- Interactive `WaveformSeekBar` backed by real `MediaExtractor` + `MediaCodec` PCM peak analysis (`WaveformExtractor`) with disk caching (`cacheDir/waveforms/<songId>.wf`).
- Live 32-band `AudioVisualizer` driven by `LiveVisualizerProcessor` (Media3 `TeeAudioProcessor`, requiring no `RECORD_AUDIO` permission).
- Full controls: Play/Pause, Previous/Next, Shuffle, Repeat (`OFF` / `ALL` / `ONE`), elapsed & total time, Favorite toggle, Playback Speed (`0.75x`–`2.0x`), Lyrics viewer, Draggable Queue sheet, Add to Playlist sheet, Sleep Timer sheet, Track Info sheet, Equalizer shortcut, and Android Sharesheet sharing.

### 4. Audio Engine, Equalizer & Sleep Timer
- `MusicPlaybackService`: Media3 `MediaSessionService` with `ExoPlayer`, audio focus, `setHandleAudioBecomingNoisy(true)` headphone-disconnect auto-pause, `MediaMetadata` population for lock-screen/Bluetooth/Android Auto controls, automatic playback state restoration, play count / history tracking, and graceful error recovery if a local audio file is deleted or unreadable.
- `EqualizerFragment` + `AudioEffectsManager`: Hardware `Equalizer` (enable/disable, presets, per-band dB sliders), `BassBoost`, and `Virtualizer` bound to ExoPlayer's active `audioSessionId` and persisted in `PreferenceManager`.
- `SleepTimerBottomSheet` + `SleepTimerManager`: Preset timers (10–60 min), custom minutes (1–240), and "End of track" auto-pause.
- `LyricsBottomSheet` + `LyricsParser`: Offline `.lrc` synced lyrics (with active-line highlight and tap-to-seek) plus embedded ID3v2 `USLT` tag parsing.

### 5. Library, Playlists & Room Database (`v2` with `MIGRATION_1_2`)
- `LibraryFragment`: 9 working tabs (**All Songs**, **Liked**, **Playlists**, **Albums**, **Artists**, **Folders**, **Recently Played**, **Most Played**, **Downloads**).
- `CollectionDetailFragment`: Dedicated view for Playlists, Albums, Artists, and Folders with **Play All**, **Shuffle**, track sorting, and playlist editing (create, rename, delete, add songs, remove songs).
- Room `MyMusicDatabase` (`version = 2`) with `PlaylistSongCrossRef` many-to-many relation, `SearchHistoryItem`, and explicit `MIGRATION_1_2` preserving existing v1 data.

### 6. Themes & Settings (`SettingsFragment`)
- Switchable themes: **Dark Neon**, **Pure AMOLED**, and **Light Mode**.
- Live Visualizer toggle, Playback Notification toggle, Default Song Sort Order, Storage/Notification permission management, Rescan Library, and Clear Play/Search History.

---

## Running & Testing

1. Open the repository in **Android Studio** (AGP `8.3.2`, JDK 17).
2. Run unit tests:
   ```bash
   ./gradlew.bat testDebugUnitTest
   ```
3. Build debug APK and instrumented test APK:
   ```bash
   ./gradlew.bat assembleDebug assembleAndroidTest
   ```
4. Connect an Android device or emulator (API 26+) and run instrumented tests:
   ```bash
   ./gradlew.bat connectedDebugAndroidTest
   ```
