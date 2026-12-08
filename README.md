# MyMusic

A production-oriented, offline-first Android music player (`com.example.mymusic`) built natively in **Java 17** and **XML** using **AndroidX Media3 (ExoPlayer)**, **MotionLayout**, **Room**, **Glide**, and **Android Palette**.

---

## Highlights

- **Offline-First MediaStore Discovery:** Scans local audio libraries across scoped and legacy storage (`MP3`, `FLAC`, `WAV`, `OGG`, `OPUS`, `AAC`, `M4A`, `AMR`, and more) with incremental Room syncing that preserves favorites, play counts, and listening history.
- **Expandable MotionLayout Player:** Smooth transition from a floating glassmorphic mini-player pill to an edge-to-edge Now Playing screen with a blurred album-art backdrop and dynamic `Palette` theming.
- **Media3 Audio Engine:** Background `MediaSessionService` playback with lock-screen, Bluetooth, and Android Auto metadata, decoder fallback, constant-bitrate seeking, audio focus, and headphone-disconnect auto-pause.
- **Real-Time Waveform & Visualizer:** Disk-cached PCM amplitude waveform seek bar (`MediaExtractor` + `MediaCodec`) and a 32-band live audio visualizer (`TeeAudioProcessor`) requiring no `RECORD_AUDIO` permission.
- **Hardware Audio Effects:** Integrated `Equalizer`, `BassBoost`, and `Virtualizer` attached to ExoPlayer's live `audioSessionId`.
- **Three Built-In Themes:** Switch seamlessly between **Dark Neon**, **Pure AMOLED**, and **Light Mode**.

---

## Tech Stack & Dependencies

| Category | Technology / Library | Version | Purpose |
| :--- | :--- | :--- | :--- |
| **Language & Build** | Java 17 · Groovy Gradle DSL · AGP | Java 17 · AGP `8.3.2` · Gradle `8.8` | Native Android build (`minSdk 26`, `compileSdk 34`, `targetSdk 34`, ViewBinding) |
| **Audio & Media** | AndroidX Media3 (`media3-exoplayer`, `media3-exoplayer-dash`, `media3-ui`, `media3-session`) | `1.3.0` | Playback engine, MediaSession, MediaController, extractors, PCM tee |
| **UI & Motion** | Material Components (`material`), `constraintlayout` (`MotionLayout`), `recyclerview` (`ConcatAdapter` / `ListAdapter`) | Material `1.11.0` · ConstraintLayout `2.1.4` | Material 3 UI, glassmorphic cards, expandable player choreography, DiffUtil lists |
| **Architecture & State** | AndroidX Lifecycle (`lifecycle-viewmodel`, `lifecycle-livedata`) | `2.7.0` | Activity-scoped `SharedMusicViewModel` and reactive LiveData streams |
| **Persistence** | AndroidX Room (`room-runtime`, `room-compiler`) | `2.6.1` | Local SQLite persistence (`v2` with explicit `MIGRATION_1_2`) |
| **Media Art & Effects** | Glide (`glide`, `compiler`), AndroidX Palette (`palette`), Lottie (`lottie`) | Glide `4.16.0` · Palette `1.0.0` · Lottie `6.3.0` | `RGB_565` artwork caching, dynamic color extraction, custom `ImageBlurUtils` |
| **Testing** | JUnit 4, AndroidX Core Testing, Espresso, `room-testing` | JUnit `4.13.2` · Core Testing `2.2.0` · Espresso `3.5.1` | Unit tests and instrumented UI/database tests |

---

## Architecture Overview

`MyMusic` follows an **MVVM + Repository + Single-Activity** architecture:

- **Single Activity Host (`MainActivity`):** Manages edge-to-edge system bar insets, bottom-tab fragment caching (`add`/`hide`/`show`), tab step-back history, `MediaController` lifecycle, dynamic `Palette` + blurred artwork backdrop updates, and the `MotionLayout` mini-player/full-player transition.
- **Host Contract (`PlaybackHost`):** Decouples Fragments and BottomSheets from `MainActivity` for playback control, tab switching, back navigation, detail navigation, dialogs, and theme recreation.
- **ViewModel (`SharedMusicViewModel`):** Holds reactive `LiveData` streams for all songs, favorites, play history, playlists, debounced search (`MediatorLiveData`), current playing track, and queue playback requests.
- **Repository (`MusicRepository`):** Coordinates `MediaStore` scanning, incremental Room upserts/deletions on a fixed background thread pool, input sanitization, and song sorting/grouping (`AlbumItem`, `ArtistItem`, `FolderItem`).
- **Playback Service (`MusicPlaybackService`):** Extends `MediaSessionService`, hosts `ExoPlayer` with `TeeAudioProcessor` (`LiveVisualizerProcessor`) and `AudioEffectsManager`, persists playback position, and bridges state via `AudioEngineBridge`.

---

## Features & Functionalities

### 1. Home Dashboard (`HomeFragment`)
- **Pinned Header & Filter Chips:** Time-of-day greeting (`TimeUtils.getGreeting()`), editable user display name, shortcuts to Search / Equalizer / Library & Playback Status, and pinned category filter chips (`All`, `Liked`, `Recent`, `Top Played`, `Under 3 min`, `4+ min`).
- **Dynamic Dashboard Sections:** Featured track banner with **Play Now** and **Shuffle** actions, quick-access **Liked** and **Playlists** cards, and horizontal carousels for **Recently Played**, **Most Played**, **Recently Added**, **Albums**, **Artists**, and **Your Playlists**.
- **Recycling Track Feed:** Built on `RecyclerView` + `ConcatAdapter` (`SingleHeaderAdapter` + `SongAdapter`) for smooth scrolling even on large local libraries, plus an empty state with one-tap **Scan Music Library**.

### 2. Real-Time Search (`SearchFragment`)
- **Debounced Queries:** `250 ms` debounced search backed by `SongDao.searchSongs` across track titles, artists, and albums.
- **Filter Chips & Suggestions:** Filter results by `All`, `Songs`, `Artists`, or `Albums`, alongside quick artist suggestion chips.
- **Persisted Search History:** Stored in Room (`SearchHistoryItem` / `SearchHistoryDao`) with tap-to-search, per-item deletion, and **Clear All**, plus a top-bar back arrow.

### 3. Expandable Now Playing & Mini-Player (`MainActivity`)
- **MotionLayout Choreography:** Floating glassmorphic `BottomNavigationView` and mini-player pill that expand seamlessly via tap, swipe-up, or swipe-down while blocking background scroll pass-through when expanded.
- **Blurred Artwork Backdrop (`ImageBlurUtils`):** Generates an off-thread 3-pass separable box-blurred artwork layer over an opaque theme base with a dynamic `Palette` gradient scrim so underlying screens never bleed through.
- **Interactive Waveform Seek Bar (`WaveformSeekBar` & `WaveformExtractor`):** Decodes PCM amplitude peaks via `MediaExtractor` + `MediaCodec`, caches them in `cacheDir/waveforms/<songId>.wf`, and supports touch scrubbing.
- **Live 32-Band Visualizer (`AudioVisualizer` & `LiveVisualizerProcessor`):** Captures real PCM audio from ExoPlayer via `TeeAudioProcessor` across `8-bit`, `16-bit`, `24-bit`, `32-bit`, and `float` PCM encodings without requiring `RECORD_AUDIO`.
- **Full Playback Controls:** Play/Pause, Previous/Next, Shuffle, Repeat (`OFF` / `ALL` / `ONE`), Favorite toggle, Playback Speed (`0.75x`–`2.0x`), Equalizer shortcut, Share via Android Sharesheet, and bottom sheets for Lyrics, Queue, Add to Playlist, Sleep Timer, and Song Info.

### 4. Audio Engine & Companion Sheets
- **Broad Audio Format & Storage Compatibility:**
  - `MediaItemMapper` uses Scoped-Storage-safe MediaStore `content://` URIs with automatic `Uri.fromFile` fallback in `MusicPlaybackService.onPlayerError` if a direct file fallback is needed.
  - `DefaultRenderersFactory` enables decoder fallback (`setEnableDecoderFallback(true)`), float PCM output, and playback parameters; `DefaultExtractorsFactory` enables constant-bitrate seeking for headerless MP3, ADTS AAC, and AMR tracks.
- **Lyrics Viewer (`LyricsBottomSheet` & `LyricsParser`):** Parses local adjacent `.lrc` synced lyric files (active-line highlighting and tap-to-seek) as well as embedded ID3v2 `USLT` lyric tags.
- **Queue Manager (`QueueBottomSheet` & `QueueAdapter`):** Live playback queue display with drag-and-drop reordering (`ItemTouchHelper`), track removal, and tap-to-jump.
- **Sleep Timer (`SleepTimerBottomSheet` & `SleepTimerManager`):** Countdown presets (10–60 min), custom duration (1–240 min), and "End of track" auto-pause with live countdown indicator.
- **Track Info (`SongInfoBottomSheet`):** Displays artist, album, duration, year, track number, file size, folder, path, play count, and extracted audio format specs (codec, sample rate, channel count, bitrate).

### 5. Library, Collections & Playlists (`LibraryFragment` & `CollectionDetailFragment`)
- **9 Library Tabs:** **All Songs**, **Liked**, **Playlists**, **Albums**, **Artists**, **Folders**, **Recently Played**, **Most Played**, and **Downloads**, with cached collection grouping and sorting.
- **Collection Detail Screen:** Dedicated drill-down for Playlists, Albums, Artists, and Folders with **Play All**, **Shuffle**, track sorting, and full playlist management (create, rename, delete, add tracks, remove tracks).
- **Consistent Step-Back Navigation:** Top-bar back arrow buttons across Library, Search, Settings, Collection Detail, and Equalizer integrated with `MainActivity`'s tab history stack and system back handling.

### 6. Equalizer & Settings (`EqualizerFragment` & `SettingsFragment`)
- **Equalizer (`AudioEffectsManager`):** Master enable/disable switch, hardware presets, per-band dB sliders, Bass Boost (`0–1000`), Surround Virtualizer (`0–1000`), and reset-to-flat, persisted in `PreferenceManager`.
- **Settings:** Theme switcher (**Dark Neon**, **AMOLED**, **Light**), display name editor, live visualizer toggle, playback notification toggle, default sort order selector, storage/notification permission status and launcher, library rescan, and play/search history clearing.

---

## Database Schema

Room database (`MyMusicDatabase`, `version = 2`) persists four entities with an explicit `MIGRATION_1_2`:
- `songs` (`Song`) — track metadata, `isFavorite`, `playCount`, `lastPlayedAt`, `dateAdded`, folder metadata, track number, year, size.
- `playlists` (`Playlist`) — playlist name, creation timestamp, artwork URI, sort order.
- `playlist_song_cross_ref` (`PlaylistSongCrossRef`) — ordered many-to-many playlist-to-song mapping with cascade delete and foreign-key indexes.
- `search_history` (`SearchHistoryItem`) — unique-indexed recent search queries with timestamps.

---

## Security & Performance Highlights

- **Network & Backup Hardening:** `network_security_config.xml` and `android:usesCleartextTraffic="false"` disallow cleartext traffic; `backup_rules.xml` and `data_extraction_rules.xml` exclude cached `waveforms` data from backups.
- **Input & File Validation:** `MusicRepository.sanitizeInputString(...)` strips control characters and caps playlist/search string lengths; `LyricsParser` enforces canonical child-path validation, `512 KB` file size limits, and `5000`-line caps; `WaveformExtractor` validates file readability, size bounds (`<= 2 GB`), and bar count (`16–512`).
- **Release Optimization:** `app/build.gradle` enables R8 code shrinking (`minifyEnabled true`) and resource shrinking (`shrinkResources true`), with `app/proguard-rules.pro` stripping `Log.v`/`Log.d` calls in release builds.
- **UI & Memory Optimization:** `MyMusicGlideModule` configures `DecodeFormat.PREFER_RGB_565` and `disallowHardwareConfig()`; `WaveformSeekBar` and `LiveVisualizerProcessor` reuse preallocated draw/audio buffers; `MainActivity` caches root tab fragments and restricts progress polling to when the player is expanded and actively playing.

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/example/mymusic/
│   ├── MainActivity.java
│   ├── MyMusicApplication.java
│   ├── adapters/          # SongAdapter, HorizontalSongAdapter, CollectionAdapter, HorizontalCollectionAdapter, PlaylistAdapter, QueueAdapter, LyricsAdapter, SearchHistoryAdapter
│   ├── audio/             # AudioEffectsManager, AudioEngineBridge, LiveVisualizerProcessor
│   ├── database/          # MyMusicDatabase (v2 + MIGRATION_1_2), SongDao, PlaylistDao, SearchHistoryDao
│   ├── fragments/         # HomeFragment, SearchFragment, LibraryFragment, SettingsFragment, EqualizerFragment, CollectionDetailFragment, BottomSheets
│   ├── models/            # Song, Playlist, PlaylistSongCrossRef, PlaylistWithDetails, SearchHistoryItem, AlbumItem, ArtistItem, FolderItem
│   ├── repositories/      # MusicRepository
│   ├── services/          # MusicPlaybackService
│   ├── utils/             # MediaItemMapper, WaveformExtractor, LyricsParser, ImageBlurUtils, MyMusicGlideModule, PreferenceManager, SleepTimerManager, SongActionsHelper, TimeUtils, PlaybackHost
│   ├── viewmodels/        # SharedMusicViewModel
│   └── views/             # WaveformSeekBar, AudioVisualizer
└── res/
    ├── drawable/          # Vector icons and glassmorphism backgrounds
    ├── layout/            # Activity, Fragment, RecyclerView item, and BottomSheet layouts
    ├── menu/              # Bottom navigation menu
    ├── values/            # Themes, colors, attributes, strings
    └── xml/               # MotionScene, network security config, backup/data-extraction rules
```

---

## Building & Testing

1. Open the project in **Android Studio** (AGP `8.3.2`, Gradle `8.8`, JDK `17`).
2. Run local JVM unit tests (`AudioAndTimerUtilsTest`, `LyricsParserTest`, `MusicRepositoryGroupingAndSortTest`, `SongModelTest`, `TimeUtilsTest`):
   ```bash
   ./gradlew.bat testDebugUnitTest
   ```
3. Build debug and release APKs:
   ```bash
   ./gradlew.bat assembleDebug
   ./gradlew.bat assembleRelease
   ```
4. Build and run instrumented tests (`MainActivityUiTest`, `MediaItemAndPreferenceTest`, `MyMusicDatabaseTest`) on a connected Android device or emulator (API 26+):
   ```bash
   ./gradlew.bat assembleAndroidTest
   ./gradlew.bat connectedDebugAndroidTest
   ```
