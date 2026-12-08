package com.example.mymusic;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.motion.widget.MotionLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.palette.graphics.Palette;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.mymusic.audio.AudioEngineBridge;
import com.example.mymusic.audio.LiveVisualizerProcessor;
import com.example.mymusic.databinding.ActivityMainBinding;
import com.example.mymusic.fragments.AddToPlaylistBottomSheet;
import com.example.mymusic.fragments.CollectionDetailFragment;
import com.example.mymusic.fragments.EqualizerFragment;
import com.example.mymusic.fragments.HomeFragment;
import com.example.mymusic.fragments.LibraryFragment;
import com.example.mymusic.fragments.LyricsBottomSheet;
import com.example.mymusic.fragments.QueueBottomSheet;
import com.example.mymusic.fragments.SearchFragment;
import com.example.mymusic.fragments.SettingsFragment;
import com.example.mymusic.fragments.SleepTimerBottomSheet;
import com.example.mymusic.fragments.SongInfoBottomSheet;
import com.example.mymusic.models.Song;
import com.example.mymusic.services.MusicPlaybackService;
import com.example.mymusic.utils.MediaItemMapper;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.PreferenceManager;
import com.example.mymusic.utils.SleepTimerManager;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.utils.TimeUtils;
import com.example.mymusic.utils.WaveformExtractor;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Single-activity host managing edge-to-edge navigation, expandable MotionLayout player,
 * MediaController lifecycle, dynamic Palette theming, waveform extraction, and live visualizer.
 */
public class MainActivity extends AppCompatActivity implements PlaybackHost {

    private static final String STATE_CURRENT_TAB = "state_current_tab";
    private static final String STATE_TAB_HISTORY = "state_tab_history";

    private ActivityMainBinding binding;
    private SharedMusicViewModel viewModel;
    private PreferenceManager preferenceManager;

    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;
    private Player.Listener playerListener;
    private boolean isPlayerExpanded = false;
    private long loadedWaveformSongId = -1L;
    private long loadedArtworkSongId = -1L;
    private int currentTabId = R.id.navigation_home;
    private final ArrayList<Integer> tabHistory = new ArrayList<>();
    private boolean isNavigatingBackTab = false;
    private long lastElapsedSecond = -1L;
    private long lastDurationSecond = -1L;

    private float miniPlayerCornerRadiusPx;
    private int miniPlayerStrokeWidthPx;
    private final java.util.concurrent.ExecutorService blurExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            updatePlaybackProgress();
            if (isPlayerExpanded && mediaController != null && mediaController.isPlaying()) {
                progressHandler.postDelayed(this, 200);
            }
        }
    };

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasAudioPermission()) {
                    viewModel.loadLocalMusic();
                } else {
                    Toast.makeText(this, "Audio permission is required to load local music.", Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        preferenceManager = new PreferenceManager(this);
        applySavedTheme();

        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(SharedMusicViewModel.class);

        setupWindowInsets();
        setupNavigation(savedInstanceState);
        setupPlayerUiControls();
        setupBackHandling();
        observeState();

        if (hasAudioPermission()) {
            viewModel.loadLocalMusic();
        } else {
            requestAudioOrNotificationPermissions();
        }
    }

    private void applySavedTheme() {
        int mode = preferenceManager.getThemeMode();
        if (mode == PreferenceManager.THEME_AMOLED) {
            setTheme(R.style.Theme_MyMusic_Amoled);
        } else if (mode == PreferenceManager.THEME_LIGHT) {
            setTheme(R.style.Theme_MyMusic_Light);
        } else {
            setTheme(R.style.Theme_MyMusic);
        }
    }

    private void setupWindowInsets() {
        final int baseBottomMargin = (int) (16 * getResources().getDisplayMetrics().density);
        final int baseTopMargin = (int) (8 * getResources().getDisplayMetrics().density);

        // BottomNavigationView floats above system nav bar via bottom margin; prevent its built-in
        // inset listener from adding duplicate bottom padding that squishes icons and labels.
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation, (v, insets) -> {
            v.setPadding(0, 0, 0, 0);
            return insets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
            int bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;

            ConstraintSet collapsedSet = binding.mainMotionLayout.getConstraintSet(R.id.collapsed);
            if (collapsedSet != null) {
                collapsedSet.setMargin(R.id.bottom_navigation, ConstraintSet.BOTTOM, bottom + baseBottomMargin);
            }
            ConstraintSet expandedSet = binding.mainMotionLayout.getConstraintSet(R.id.expanded);
            if (expandedSet != null) {
                expandedSet.setMargin(R.id.now_playing_top_bar, ConstraintSet.TOP, top + baseTopMargin);
                expandedSet.setMargin(R.id.now_playing_controls, ConstraintSet.BOTTOM, bottom + baseBottomMargin);
            }
            return insets;
        });
    }

    private void setupNavigation(Bundle savedInstanceState) {
        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            fm.beginTransaction()
                    .setReorderingAllowed(true)
                    .add(R.id.nav_host_fragment, new HomeFragment(), "tab_home")
                    .commit();
        } else {
            currentTabId = savedInstanceState.getInt(STATE_CURRENT_TAB, R.id.navigation_home);
            ArrayList<Integer> savedHistory = savedInstanceState.getIntegerArrayList(STATE_TAB_HISTORY);
            if (savedHistory != null) {
                tabHistory.clear();
                tabHistory.addAll(savedHistory);
            }
        }

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            if (fm.getBackStackEntryCount() > 0) {
                fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
            int id = item.getItemId();
            if (!isNavigatingBackTab && id != currentTabId) {
                if (id == R.id.navigation_home) {
                    tabHistory.clear();
                } else {
                    tabHistory.remove(Integer.valueOf(id));
                    tabHistory.add(currentTabId);
                }
            }
            currentTabId = id;

            String targetTag = getTabTag(id);
            Fragment target = fm.findFragmentByTag(targetTag);
            androidx.fragment.app.FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
            for (Fragment existing : fm.getFragments()) {
                if (existing != null && existing != target && existing.isAdded() && !existing.isHidden()) {
                    tx.hide(existing);
                }
            }
            if (target == null) {
                tx.add(R.id.nav_host_fragment, createTabFragment(id), targetTag);
            } else {
                tx.show(target);
            }
            tx.commit();
            return true;
        });
    }

    private String getTabTag(int navId) {
        if (navId == R.id.navigation_search) return "tab_search";
        if (navId == R.id.navigation_library) return "tab_library";
        if (navId == R.id.navigation_settings) return "tab_settings";
        return "tab_home";
    }

    private Fragment createTabFragment(int navId) {
        if (navId == R.id.navigation_search) return new SearchFragment();
        if (navId == R.id.navigation_library) return new LibraryFragment();
        if (navId == R.id.navigation_settings) return new SettingsFragment();
        return new HomeFragment();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CURRENT_TAB, currentTabId);
        outState.putIntegerArrayList(STATE_TAB_HISTORY, tabHistory);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupPlayerUiControls() {
        float density = getResources().getDisplayMetrics().density;
        miniPlayerCornerRadiusPx = 20f * density;
        miniPlayerStrokeWidthPx = Math.max(1, Math.round(density));

        binding.nowPlayingContainer.setOnClickListener(v -> {
            if (!isPlayerExpanded) {
                binding.mainMotionLayout.transitionToEnd();
            }
        });

        final int touchSlop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] downPos = new float[2];
        final boolean[] gestureHandled = new boolean[1];
        binding.nowPlayingContainer.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downPos[0] = event.getRawX();
                    downPos[1] = event.getRawY();
                    gestureHandled[0] = false;
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (!gestureHandled[0]) {
                        float dx = event.getRawX() - downPos[0];
                        float dy = event.getRawY() - downPos[1];
                        if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                            if (!isPlayerExpanded && dy < -touchSlop) {
                                gestureHandled[0] = true;
                                binding.mainMotionLayout.transitionToEnd();
                            } else if (isPlayerExpanded && dy > touchSlop) {
                                gestureHandled[0] = true;
                                binding.mainMotionLayout.transitionToStart();
                            }
                        }
                    }
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    if (!gestureHandled[0]) {
                        float dx = event.getRawX() - downPos[0];
                        float dy = event.getRawY() - downPos[1];
                        if (Math.hypot(dx, dy) <= touchSlop) {
                            v.performClick();
                        }
                    }
                    return true;
                case android.view.MotionEvent.ACTION_CANCEL:
                    gestureHandled[0] = false;
                    return true;
            }
            return true;
        });

        binding.btnCollapse.setOnClickListener(v -> binding.mainMotionLayout.transitionToStart());

        binding.mainMotionLayout.setTransitionListener(new MotionLayout.TransitionListener() {
            @Override
            public void onTransitionStarted(MotionLayout motionLayout, int startId, int endId) {
                if (endId == R.id.expanded) {
                    updatePlaybackProgress();
                }
            }

            @Override
            public void onTransitionChange(MotionLayout motionLayout, int startId, int endId, float progress) {
                applyExpansionBackdrop(progress);
            }

            @Override
            public void onTransitionCompleted(MotionLayout motionLayout, int currentId) {
                isPlayerExpanded = (currentId == R.id.expanded);
                applyExpansionBackdrop(isPlayerExpanded ? 1f : 0f);
                progressHandler.removeCallbacks(progressRunnable);
                if (isPlayerExpanded && mediaController != null && mediaController.isPlaying()) {
                    updatePlaybackProgress();
                    progressHandler.postDelayed(progressRunnable, 200);
                }
                syncVisualizerListener();
            }

            @Override
            public void onTransitionTrigger(MotionLayout motionLayout, int triggerId, boolean positive, float progress) {}
        });

        binding.miniPlayPauseBtn.setOnClickListener(v -> togglePlayPause());
        binding.fabPlayPause.setOnClickListener(v -> togglePlayPause());

        binding.miniNextBtn.setOnClickListener(v -> {
            if (mediaController != null) mediaController.seekToNext();
        });
        binding.btnNext.setOnClickListener(v -> {
            if (mediaController != null) mediaController.seekToNext();
        });
        binding.btnPrev.setOnClickListener(v -> {
            if (mediaController != null) mediaController.seekToPrevious();
        });

        binding.btnShuffle.setOnClickListener(v -> {
            if (mediaController != null) {
                boolean next = !mediaController.getShuffleModeEnabled();
                mediaController.setShuffleModeEnabled(next);
                preferenceManager.setShuffleEnabled(next);
                updateShuffleRepeatButtons();
            }
        });

        binding.btnRepeat.setOnClickListener(v -> {
            if (mediaController != null) {
                int mode = mediaController.getRepeatMode();
                int nextMode;
                if (mode == Player.REPEAT_MODE_OFF) {
                    nextMode = Player.REPEAT_MODE_ALL;
                } else if (mode == Player.REPEAT_MODE_ALL) {
                    nextMode = Player.REPEAT_MODE_ONE;
                } else {
                    nextMode = Player.REPEAT_MODE_OFF;
                }
                mediaController.setRepeatMode(nextMode);
                preferenceManager.setRepeatMode(nextMode);
                updateShuffleRepeatButtons();
            }
        });

        binding.waveformSeekbar.setOnProgressListener((progress, fromUser) -> {
            if (fromUser && mediaController != null) {
                long duration = mediaController.getDuration();
                if (duration > 0) {
                    long targetMs = (long) (duration * progress);
                    mediaController.seekTo(targetMs);
                    binding.txtElapsedTime.setText(TimeUtils.formatDuration(targetMs));
                }
            }
        });

        binding.btnFavorite.setOnClickListener(v -> {
            Song current = viewModel.getCurrentPlayingSong().getValue();
            if (current != null) {
                viewModel.toggleFavorite(current);
            }
        });

        binding.btnEqualizer.setOnClickListener(v -> openEqualizer());
        binding.btnShare.setOnClickListener(v -> shareSong(viewModel.getCurrentPlayingSong().getValue()));
        binding.btnSpeed.setOnClickListener(v -> showSpeedSelectorDialog());
        binding.btnLyrics.setOnClickListener(v -> {
            if (viewModel.getCurrentPlayingSong().getValue() != null) {
                new LyricsBottomSheet().show(getSupportFragmentManager(), "lyrics_sheet");
            } else {
                Toast.makeText(this, "Select a track first", Toast.LENGTH_SHORT).show();
            }
        });
        binding.btnQueue.setOnClickListener(v ->
                new QueueBottomSheet().show(getSupportFragmentManager(), "queue_sheet"));
        binding.btnAddToPlaylist.setOnClickListener(v ->
                openAddToPlaylist(viewModel.getCurrentPlayingSong().getValue()));
        binding.btnTimer.setOnClickListener(v ->
                new SleepTimerBottomSheet().show(getSupportFragmentManager(), "timer_sheet"));
        binding.btnInfo.setOnClickListener(v ->
                openSongInfo(viewModel.getCurrentPlayingSong().getValue()));

        updateSpeedLabel(preferenceManager.getPlaybackSpeed());
    }

    private void setupBackHandling() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.mainMotionLayout.getCurrentState() == R.id.expanded) {
                    binding.mainMotionLayout.transitionToStart();
                } else if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                    getSupportFragmentManager().popBackStack();
                } else if (!tabHistory.isEmpty() || currentTabId != R.id.navigation_home) {
                    navigateBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void observeState() {
        viewModel.getAllLocalSongs().observe(this, songs -> {
            viewModel.restoreLastPlaybackIfNeeded(songs);
            // Refresh current song's favorite/playCount flags if DB updated
            Song current = viewModel.getCurrentPlayingSong().getValue();
            if (current != null && songs != null) {
                for (Song s : songs) {
                    if (s.id == current.id && !s.equals(current)) {
                        viewModel.setCurrentPlayingSong(s);
                        break;
                    }
                }
            }
        });

        viewModel.getCurrentPlayingSong().observe(this, this::bindSongToPlayerUi);

        viewModel.getPlaybackRequest().observe(this, request -> {
            if (request != null && mediaController != null) {
                executePlaybackRequest(request);
                viewModel.clearPlaybackRequest();
            }
        });

        viewModel.getStatusMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                viewModel.clearStatusMessage();
            }
        });

        AudioEngineBridge.getInstance().getPlaybackError().observe(this, err -> {
            if (err != null && !err.isEmpty()) {
                Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                AudioEngineBridge.getInstance().clearPlaybackError();
            }
        });

        SleepTimerManager.getInstance().getRemainingMs().observe(this, ms -> updateTimerIconTint());
        SleepTimerManager.getInstance().getStopAtEndOfTrack().observe(this, end -> updateTimerIconTint());
    }

    private void updateTimerIconTint() {
        boolean active = SleepTimerManager.getInstance().isActive();
        int color = active
                ? ContextCompat.getColor(this, R.color.neon_blue)
                : resolveThemeColor(android.R.attr.textColorSecondary);
        binding.btnTimer.setImageTintList(ColorStateList.valueOf(color));
    }

    private void bindSongToPlayerUi(@Nullable Song song) {
        if (song == null) {
            binding.miniSongTitle.setText("Not Playing");
            binding.miniSongArtist.setText("Select a track to start");
            binding.fullSongTitle.setText("Not Playing");
            binding.fullSongArtist.setText("Select a track to start");
            binding.txtTotalTime.setText("0:00");
            binding.txtElapsedTime.setText("0:00");
            lastElapsedSecond = -1L;
            lastDurationSecond = -1L;
            binding.waveformSeekbar.resetBaselineWaveform();
            binding.nowPlayingBlurBg.setImageDrawable(null);
            return;
        }

        binding.miniSongTitle.setText(song.title);
        binding.miniSongArtist.setText(song.artist);
        binding.fullSongTitle.setText(song.title);
        binding.fullSongArtist.setText(song.artist + " · " + song.album);
        binding.txtTotalTime.setText(TimeUtils.formatDuration(song.duration));

        updateFavoriteButton(song.isFavorite);
        updateQueuePositionLabel();

        if (loadedWaveformSongId != song.id) {
            loadedWaveformSongId = song.id;
            lastElapsedSecond = -1L;
            lastDurationSecond = -1L;
            binding.waveformSeekbar.resetBaselineWaveform();
            final long expectedId = song.id;
            WaveformExtractor.extractAsync(this, song.id, song.data, (id, bars) ->
                    runOnUiThread(() -> {
                        if (binding != null && loadedWaveformSongId == expectedId) {
                            binding.waveformSeekbar.setWaveform(bars);
                        }
                    }));
        }

        if (loadedArtworkSongId != song.id) {
            loadedArtworkSongId = song.id;
            if (song.artworkUri == null || song.artworkUri.isEmpty()) {
                Glide.with(this).clear(binding.albumArt);
                binding.albumArt.setImageResource(R.drawable.ic_music_note);
                binding.nowPlayingBlurBg.setImageDrawable(null);
                applyDefaultPaletteColors();
                return;
            }
            final long expectedSongId = song.id;
            Glide.with(this)
                    .asBitmap()
                    .load(song.artworkUri)
                    .override(640, 640)
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .placeholder(R.drawable.ic_music_note)
                    .error(R.drawable.ic_music_note)
                    .listener(new RequestListener<Bitmap>() {
                        @Override
                        public boolean onLoadFailed(@Nullable GlideException e,
                                                    @Nullable Object model,
                                                    @NonNull Target<Bitmap> target,
                                                    boolean isFirstResource) {
                            if (binding != null && loadedArtworkSongId == expectedSongId) {
                                binding.nowPlayingBlurBg.setImageDrawable(null);
                                applyDefaultPaletteColors();
                            }
                            return false;
                        }

                        @Override
                        public boolean onResourceReady(@NonNull Bitmap resource,
                                                       @NonNull Object model,
                                                       Target<Bitmap> target,
                                                       @NonNull DataSource dataSource,
                                                       boolean isFirstResource) {
                            if (binding == null || loadedArtworkSongId != expectedSongId) {
                                return false;
                            }
                            Bitmap downscaled = com.example.mymusic.utils.ImageBlurUtils
                                    .downscaleCopy(resource, 96);
                            if (downscaled != null) {
                                blurExecutor.execute(() -> {
                                    Bitmap blurred = com.example.mymusic.utils.ImageBlurUtils
                                            .blurInPlace(downscaled, 8);
                                    runOnUiThread(() -> {
                                        if (binding != null && loadedArtworkSongId == expectedSongId && blurred != null) {
                                            binding.nowPlayingBlurBg.setImageBitmap(blurred);
                                        }
                                    });
                                });
                            }
                            Palette.from(resource)
                                    .maximumColorCount(16)
                                    .generate(palette -> {
                                        if (binding != null && loadedArtworkSongId == expectedSongId) {
                                            applyPaletteColors(palette);
                                        }
                                    });
                            return false;
                        }
                    })
                    .into(binding.albumArt);
        }
    }

    private void applyExpansionBackdrop(float progress) {
        float clamped = Math.max(0f, Math.min(1f, progress));
        binding.nowPlayingOpaqueBg.setAlpha(clamped);
        binding.nowPlayingBlurBg.setAlpha(clamped * 0.55f);
        binding.nowPlayingAmbientBg.setAlpha(clamped * 0.85f);
        binding.nowPlayingContainer.setRadius(miniPlayerCornerRadiusPx * (1f - clamped));
        binding.nowPlayingContainer.setStrokeWidth(clamped > 0.95f ? 0 : miniPlayerStrokeWidthPx);
    }

    private void applyPaletteColors(@Nullable Palette palette) {
        if (palette == null) {
            applyDefaultPaletteColors();
            return;
        }
        int defaultAccent = ContextCompat.getColor(this, R.color.neon_purple_light);
        int secondaryAccent = ContextCompat.getColor(this, R.color.neon_blue);
        int bgColor = resolveThemeColor(android.R.attr.colorBackground);
        boolean isLight = ColorUtils.calculateLuminance(bgColor) > 0.5;
        int vibrant = palette.getVibrantColor(palette.getLightVibrantColor(defaultAccent));
        int darkMuted = palette.getDarkMutedColor(bgColor);

        binding.fabPlayPause.setBackgroundTintList(ColorStateList.valueOf(vibrant));
        binding.waveformSeekbar.setProgressColor(vibrant);
        binding.audioVisualizer.setAccentColors(vibrant, secondaryAccent);

        int topGlow = ColorUtils.setAlphaComponent(vibrant, isLight ? 75 : 120);
        int bottomColor = ColorUtils.setAlphaComponent(isLight ? bgColor : darkMuted, 235);
        GradientDrawable gradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topGlow, bottomColor}
        );
        binding.nowPlayingAmbientBg.setBackground(gradient);
    }

    private void applyDefaultPaletteColors() {
        int purple = ContextCompat.getColor(this, R.color.neon_purple_light);
        int blue = ContextCompat.getColor(this, R.color.neon_blue);
        binding.fabPlayPause.setBackgroundTintList(ColorStateList.valueOf(purple));
        binding.waveformSeekbar.setProgressColor(purple);
        binding.audioVisualizer.setAccentColors(purple, blue);
        binding.nowPlayingAmbientBg.setBackground(null);
    }

    private void updateFavoriteButton(boolean isFavorite) {
        if (isFavorite) {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_filled);
            binding.btnFavorite.setImageTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.neon_pink)));
        } else {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_border);
            binding.btnFavorite.setImageTintList(ColorStateList.valueOf(
                    resolveThemeColor(com.google.android.material.R.attr.colorOnSurface)));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, MusicPlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                attachPlayerListener();
                syncControllerStateToUi();

                SharedMusicViewModel.PlaybackRequest pending = viewModel.getPlaybackRequest().getValue();
                if (pending != null) {
                    executePlaybackRequest(pending);
                    viewModel.clearPlaybackRequest();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Playback service connection unavailable", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void attachPlayerListener() {
        if (mediaController == null) return;
        if (playerListener != null) {
            mediaController.removeListener(playerListener);
        }
        playerListener = new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                viewModel.setIsPlaying(isPlaying);
                updatePlayPauseIcons(isPlaying);
                progressHandler.removeCallbacks(progressRunnable);
                if (isPlaying && isPlayerExpanded) {
                    progressHandler.post(progressRunnable);
                } else if (!isPlaying) {
                    binding.audioVisualizer.clear();
                }
                syncVisualizerListener();
            }

            @Override
            public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
                syncCurrentSongFromMediaItem(mediaItem);
                updateQueuePositionLabel();
                updatePlaybackProgress();
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    updatePlaybackProgress();
                }
            }

            @Override
            public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
                updateShuffleRepeatButtons();
            }

            @Override
            public void onRepeatModeChanged(int repeatMode) {
                updateShuffleRepeatButtons();
            }
        };
        mediaController.addListener(playerListener);
    }

    private void syncControllerStateToUi() {
        if (mediaController == null) return;
        boolean playing = mediaController.isPlaying();
        viewModel.setIsPlaying(playing);
        updatePlayPauseIcons(playing);
        updateShuffleRepeatButtons();
        updateSpeedLabel(mediaController.getPlaybackParameters().speed);

        MediaItem currentItem = mediaController.getCurrentMediaItem();
        if (currentItem != null) {
            syncCurrentSongFromMediaItem(currentItem);
        }
        updateQueuePositionLabel();
        if (isPlayerExpanded) {
            updatePlaybackProgress();
            if (playing) {
                progressHandler.removeCallbacks(progressRunnable);
                progressHandler.post(progressRunnable);
            }
        }
        syncVisualizerListener();
    }

    private void syncCurrentSongFromMediaItem(@Nullable MediaItem mediaItem) {
        if (mediaItem == null) return;
        long songId = MediaItemMapper.extractSongId(mediaItem);
        if (songId <= 0) return;
        List<Song> songs = viewModel.getAllLocalSongs().getValue();
        if (songs != null) {
            for (Song s : songs) {
                if (s.id == songId) {
                    Song existing = viewModel.getCurrentPlayingSong().getValue();
                    if (existing == null || existing.id != songId) {
                        viewModel.setCurrentPlayingSong(s);
                    }
                    return;
                }
            }
        }
    }

    private void executePlaybackRequest(SharedMusicViewModel.PlaybackRequest request) {
        if (mediaController == null || request.queue.isEmpty()) return;
        List<MediaItem> mediaItems = MediaItemMapper.toMediaItems(request.queue);
        if (mediaItems.isEmpty()) return;

        int safeIndex = Math.max(0, Math.min(request.startIndex, mediaItems.size() - 1));
        mediaController.setShuffleModeEnabled(request.shuffle);
        preferenceManager.setShuffleEnabled(request.shuffle);

        long startPos = request.startPositionMs > 0 ? request.startPositionMs : C.TIME_UNSET;
        mediaController.setMediaItems(mediaItems, safeIndex, startPos);
        mediaController.prepare();
        if (request.autoPlay) {
            mediaController.play();
        }
        updateShuffleRepeatButtons();
        updateQueuePositionLabel();
    }

    private void togglePlayPause() {
        if (mediaController == null) return;
        if (mediaController.getMediaItemCount() == 0) {
            List<Song> songs = viewModel.getAllLocalSongs().getValue();
            if (songs != null && !songs.isEmpty()) {
                viewModel.playQueue(songs, 0, preferenceManager.isShuffleEnabled());
            } else {
                Toast.makeText(this, "No tracks in library", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (mediaController.isPlaying()) {
            mediaController.pause();
        } else {
            mediaController.play();
        }
    }

    private void updatePlayPauseIcons(boolean isPlaying) {
        int res = isPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
        binding.fabPlayPause.setImageResource(res);
        binding.miniPlayPauseBtn.setImageResource(res);
    }

    private void updateShuffleRepeatButtons() {
        if (mediaController == null) return;
        boolean shuffle = mediaController.getShuffleModeEnabled();
        binding.btnShuffle.setAlpha(shuffle ? 1.0f : 0.45f);
        binding.btnShuffle.setImageTintList(ColorStateList.valueOf(shuffle
                ? ContextCompat.getColor(this, R.color.neon_blue)
                : resolveThemeColor(com.google.android.material.R.attr.colorOnSurface)));

        int repeat = mediaController.getRepeatMode();
        if (repeat == Player.REPEAT_MODE_ONE) {
            binding.btnRepeat.setImageResource(R.drawable.ic_repeat_one);
            binding.btnRepeat.setAlpha(1.0f);
            binding.btnRepeat.setImageTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.neon_blue)));
        } else if (repeat == Player.REPEAT_MODE_ALL) {
            binding.btnRepeat.setImageResource(R.drawable.ic_repeat);
            binding.btnRepeat.setAlpha(1.0f);
            binding.btnRepeat.setImageTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.neon_blue)));
        } else {
            binding.btnRepeat.setImageResource(R.drawable.ic_repeat);
            binding.btnRepeat.setAlpha(0.45f);
            binding.btnRepeat.setImageTintList(ColorStateList.valueOf(
                    resolveThemeColor(com.google.android.material.R.attr.colorOnSurface)));
        }
    }

    private void updateQueuePositionLabel() {
        if (mediaController != null && mediaController.getMediaItemCount() > 0) {
            int idx = mediaController.getCurrentMediaItemIndex() + 1;
            int total = mediaController.getMediaItemCount();
            binding.txtQueuePosition.setText("Track " + idx + " of " + total);
        } else {
            binding.txtQueuePosition.setText("Offline Library");
        }
    }

    private void updatePlaybackProgress() {
        if (mediaController == null) return;
        long position = Math.max(0L, mediaController.getCurrentPosition());
        long duration = mediaController.getDuration();
        if (duration > 0) {
            float progress = (float) position / duration;
            binding.waveformSeekbar.setProgress(progress);
            long elapsedSec = position / 1000L;
            if (elapsedSec != lastElapsedSecond) {
                lastElapsedSecond = elapsedSec;
                binding.txtElapsedTime.setText(TimeUtils.formatDuration(position));
            }
            long durationSec = duration / 1000L;
            if (durationSec != lastDurationSecond) {
                lastDurationSecond = durationSec;
                binding.txtTotalTime.setText(TimeUtils.formatDuration(duration));
            }
        }
    }

    private void syncVisualizerListener() {
        LiveVisualizerProcessor processor = AudioEngineBridge.getInstance().getVisualizerProcessor();
        if (processor == null) return;
        boolean shouldVisualize = isPlayerExpanded
                && mediaController != null
                && mediaController.isPlaying()
                && preferenceManager.isVisualizerEnabled();
        if (shouldVisualize) {
            processor.setListener(amplitudes -> {
                if (binding != null) {
                    binding.audioVisualizer.updateAmplitudes(amplitudes);
                }
            });
        } else {
            processor.setListener(null);
            binding.audioVisualizer.clear();
        }
    }

    private void showSpeedSelectorDialog() {
        final float[] speeds = {0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f};
        final String[] labels = {"0.75x", "1.0x (Normal)", "1.25x", "1.5x", "1.75x", "2.0x"};
        float current = preferenceManager.getPlaybackSpeed();
        int checked = 1;
        for (int i = 0; i < speeds.length; i++) {
            if (Math.abs(speeds[i] - current) < 0.05f) {
                checked = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Playback Speed")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    float chosen = speeds[which];
                    preferenceManager.setPlaybackSpeed(chosen);
                    updateSpeedLabel(chosen);
                    if (mediaController != null) {
                        mediaController.setPlaybackSpeed(chosen);
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateSpeedLabel(float speed) {
        binding.btnSpeed.setText(String.format(Locale.US, "%.2gx", speed));
    }

    @Override
    protected void onStop() {
        super.onStop();
        progressHandler.removeCallbacks(progressRunnable);
        LiveVisualizerProcessor processor = AudioEngineBridge.getInstance().getVisualizerProcessor();
        if (processor != null) {
            processor.setListener(null);
        }
        if (mediaController != null && playerListener != null) {
            mediaController.removeListener(playerListener);
            playerListener = null;
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
        }
        mediaController = null;
    }

    @Override
    protected void onDestroy() {
        blurExecutor.shutdownNow();
        super.onDestroy();
    }

    private boolean hasAudioPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private int resolveThemeColor(int attr) {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    // --- PlaybackHost implementation ---

    @Nullable
    @Override
    public MediaController getPlaybackController() {
        return mediaController;
    }

    @Override
    public void switchBottomTab(int navItemId) {
        binding.bottomNavigation.setSelectedItemId(navItemId);
    }

    @Override
    public void navigateBack() {
        if (binding.mainMotionLayout.getCurrentState() == R.id.expanded) {
            binding.mainMotionLayout.transitionToStart();
        } else if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
        } else if (!tabHistory.isEmpty()) {
            int previousTab = tabHistory.remove(tabHistory.size() - 1);
            isNavigatingBackTab = true;
            try {
                binding.bottomNavigation.setSelectedItemId(previousTab);
            } finally {
                isNavigatingBackTab = false;
            }
        } else if (currentTabId != R.id.navigation_home) {
            binding.bottomNavigation.setSelectedItemId(R.id.navigation_home);
        }
    }

    @Override
    public void openEqualizer() {
        if (binding.mainMotionLayout.getCurrentState() == R.id.expanded) {
            binding.mainMotionLayout.transitionToStart();
        }
        pushOverlayFragment(new EqualizerFragment(), "equalizer");
    }

    @Override
    public void openCollectionDetail(int mode, long id, String title, String subtitle, String extraKey) {
        pushOverlayFragment(
                CollectionDetailFragment.newInstance(mode, id, title, subtitle, extraKey),
                "collection_detail"
        );
    }

    private void pushOverlayFragment(Fragment overlay, String backStackName) {
        FragmentManager fm = getSupportFragmentManager();
        androidx.fragment.app.FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (Fragment existing : fm.getFragments()) {
            if (existing != null && existing.isAdded() && !existing.isHidden()) {
                tx.hide(existing);
            }
        }
        tx.add(R.id.nav_host_fragment, overlay)
                .addToBackStack(backStackName)
                .commit();
    }

    @Override
    public void openAddToPlaylist(@Nullable Song song) {
        if (song == null) {
            Toast.makeText(this, "Select a track first", Toast.LENGTH_SHORT).show();
            return;
        }
        AddToPlaylistBottomSheet.newInstance(song.id)
                .show(getSupportFragmentManager(), "add_to_playlist");
    }

    @Override
    public void openSongInfo(@Nullable Song song) {
        if (song == null) {
            Toast.makeText(this, "Select a track first", Toast.LENGTH_SHORT).show();
            return;
        }
        SongInfoBottomSheet.newInstance(song.id)
                .show(getSupportFragmentManager(), "song_info");
    }

    @Override
    public void shareSong(@Nullable Song song) {
        if (song == null) {
            Toast.makeText(this, "Select a track first", Toast.LENGTH_SHORT).show();
            return;
        }
        SongActionsHelper.shareSongText(this, song);
    }

    @Override
    public void playNextInQueue(Song song) {
        if (song == null) return;
        if (mediaController == null || mediaController.getMediaItemCount() == 0) {
            viewModel.playSong(song);
            return;
        }
        int insertIndex = mediaController.getCurrentMediaItemIndex() + 1;
        mediaController.addMediaItem(insertIndex, MediaItemMapper.toMediaItem(song));
        Toast.makeText(this, "\"" + song.title + "\" will play next", Toast.LENGTH_SHORT).show();
        updateQueuePositionLabel();
    }

    @Override
    public void requestRescanLibrary() {
        if (hasAudioPermission()) {
            viewModel.loadLocalMusic();
        } else {
            requestAudioOrNotificationPermissions();
        }
    }

    @Override
    public void requestAudioOrNotificationPermissions() {
        List<String> needed = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_AUDIO);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
        }
        if (!needed.isEmpty()) {
            permissionLauncher.launch(needed.toArray(new String[0]));
        } else {
            Toast.makeText(this, "All required permissions are already granted", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void applyThemeAndRecreate() {
        recreate();
    }

    @Override
    public void showCreatePlaylistDialog(@Nullable Long attachSongId) {
        final EditText input = new EditText(this);
        input.setHint("Playlist name");
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Create Playlist")
                .setView(input)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Enter a playlist name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (attachSongId != null && attachSongId > 0) {
                        viewModel.createPlaylistAndAddSong(name, attachSongId);
                    } else {
                        viewModel.createPlaylist(name);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
