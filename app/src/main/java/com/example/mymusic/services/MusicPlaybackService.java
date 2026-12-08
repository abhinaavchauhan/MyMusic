package com.example.mymusic.services;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.example.mymusic.audio.AudioEffectsManager;
import com.example.mymusic.audio.AudioEngineBridge;
import com.example.mymusic.audio.LiveVisualizerProcessor;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.MediaItemMapper;
import com.example.mymusic.utils.PreferenceManager;
import com.example.mymusic.utils.SleepTimerManager;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Media3 foreground playback service handling MediaSession, audio focus, hardware effects,
 * live PCM visualization, sleep timer pausing, and graceful missing-file recovery.
 */
@OptIn(markerClass = UnstableApi.class)
public class MusicPlaybackService extends MediaSessionService {

    private MediaSession mediaSession = null;
    private ExoPlayer player = null;
    private AudioEffectsManager audioEffectsManager;
    private LiveVisualizerProcessor visualizerProcessor;
    private PreferenceManager preferenceManager;
    private MusicRepository repository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private long lastRecordedSongId = -1L;

    @Override
    public void onCreate() {
        super.onCreate();
        preferenceManager = new PreferenceManager(this);
        repository = new MusicRepository(getApplication());
        audioEffectsManager = new AudioEffectsManager(this);
        visualizerProcessor = new LiveVisualizerProcessor();
        visualizerProcessor.setEnabled(preferenceManager.isVisualizerEnabled());

        AudioEngineBridge.getInstance().register(audioEffectsManager, visualizerProcessor);

        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this) {
            @Nullable
            @Override
            protected AudioSink buildAudioSink(
                    @NonNull Context context,
                    boolean enableFloatOutput,
                    boolean enableAudioTrackPlaybackParams) {
                return new DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .setAudioProcessors(new androidx.media3.common.audio.AudioProcessor[]{
                                new TeeAudioProcessor(visualizerProcessor)
                        })
                        .build();
            }
        };
        renderersFactory
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                .setEnableDecoderFallback(true)
                .setEnableAudioFloatOutput(true)
                .setEnableAudioTrackPlaybackParams(true);

        DefaultExtractorsFactory extractorsFactory = new DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
                .setConstantBitrateSeekingAlwaysEnabled(true);

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build();

        player = new ExoPlayer.Builder(this, renderersFactory)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this, extractorsFactory))
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build();

        // Restore user playback preferences
        player.setShuffleModeEnabled(preferenceManager.isShuffleEnabled());
        player.setRepeatMode(preferenceManager.getRepeatMode());
        float savedSpeed = preferenceManager.getPlaybackSpeed();
        player.setPlaybackParameters(new PlaybackParameters(savedSpeed));

        int sessionId = player.getAudioSessionId();
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
            audioEffectsManager.attachToAudioSession(sessionId);
        }

        player.addListener(new Player.Listener() {
            @Override
            public void onAudioSessionIdChanged(int audioSessionId) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                    audioEffectsManager.attachToAudioSession(audioSessionId);
                }
            }

            @Override
            public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                        && SleepTimerManager.getInstance().consumeEndOfTrackStop()) {
                    player.pause();
                }
                if (mediaItem != null) {
                    long songId = MediaItemMapper.extractSongId(mediaItem);
                    if (songId > 0) {
                        preferenceManager.setLastSongId(songId);
                        if (songId != lastRecordedSongId) {
                            lastRecordedSongId = songId;
                            repository.recordPlayback(songId);
                        }
                    }
                }
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                if (!isPlaying && player.getCurrentMediaItem() != null) {
                    long songId = MediaItemMapper.extractSongId(player.getCurrentMediaItem());
                    if (songId > 0) {
                        preferenceManager.setLastSongId(songId);
                        preferenceManager.setLastPositionMs(player.getCurrentPosition());
                    }
                }
            }

            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                MediaItem failedItem = player.getCurrentMediaItem();
                String title = failedItem != null && failedItem.mediaMetadata.title != null
                        ? failedItem.mediaMetadata.title.toString()
                        : "Track";
                String filePath = failedItem != null && failedItem.mediaMetadata.extras != null
                        ? failedItem.mediaMetadata.extras.getString(MediaItemMapper.EXTRA_FILE_PATH)
                        : null;

                int currentIdx = player.getCurrentMediaItemIndex();
                if (failedItem != null
                        && failedItem.localConfiguration != null
                        && "content".equals(failedItem.localConfiguration.uri.getScheme())
                        && filePath != null && !filePath.isEmpty()) {
                    File directFile = new File(filePath);
                    if (directFile.exists() && directFile.canRead() && currentIdx >= 0) {
                        MediaItem fallbackItem = failedItem.buildUpon()
                                .setUri(android.net.Uri.fromFile(directFile))
                                .build();
                        player.replaceMediaItem(currentIdx, fallbackItem);
                        player.prepare();
                        player.play();
                        return;
                    }
                }

                boolean fileMissing = filePath != null && !filePath.isEmpty() && !new File(filePath).exists();
                if (fileMissing && failedItem != null && failedItem.localConfiguration != null) {
                    try (android.os.ParcelFileDescriptor pfd =
                                 getContentResolver().openFileDescriptor(failedItem.localConfiguration.uri, "r")) {
                        if (pfd != null) {
                            fileMissing = false;
                        }
                    } catch (Exception ignored) {
                    }
                }
                AudioEngineBridge.getInstance().postPlaybackError(
                        fileMissing
                                ? "\"" + title + "\" is no longer available on storage."
                                : "Audio format not supported for \"" + title + "\"."
                );

                // Remove unavailable track and continue to next item if possible
                if (player.getMediaItemCount() > 1 && currentIdx >= 0 && currentIdx < player.getMediaItemCount()) {
                    player.removeMediaItem(currentIdx);
                    player.prepare();
                    player.play();
                } else {
                    player.stop();
                }
            }
        });

        SleepTimerManager.getInstance().setOnTimerExpiredListener(() ->
                mainHandler.post(() -> {
                    if (player != null && player.isPlaying()) {
                        player.pause();
                    }
                }));

        mediaSession = new MediaSession.Builder(this, player)
                .setCallback(new MediaSession.Callback() {
                    @NonNull
                    @Override
                    public MediaSession.ConnectionResult onConnect(
                            @NonNull MediaSession session,
                            @NonNull MediaSession.ControllerInfo controller) {
                        if (!isAllowedController(controller)) {
                            return MediaSession.ConnectionResult.reject();
                        }
                        return MediaSession.Callback.super.onConnect(session, controller);
                    }

                    @NonNull
                    @Override
                    public ListenableFuture<List<MediaItem>> onAddMediaItems(
                            @NonNull MediaSession session,
                            @NonNull MediaSession.ControllerInfo controller,
                            @NonNull List<MediaItem> mediaItems) {
                        if (!getPackageName().equals(controller.getPackageName())
                                && controller.getUid() != Process.myUid()) {
                            return Futures.immediateFuture(new ArrayList<>());
                        }
                        List<MediaItem> validated = new ArrayList<>(mediaItems.size());
                        for (MediaItem item : mediaItems) {
                            if (isSafeMediaItem(item)) {
                                validated.add(item);
                            }
                        }
                        return Futures.immediateFuture(validated);
                    }
                })
                .build();
    }

    private boolean isAllowedController(@Nullable MediaSession.ControllerInfo controller) {
        if (controller == null) return false;
        return getPackageName().equals(controller.getPackageName())
                || controller.getUid() == Process.myUid()
                || controller.getUid() == Process.SYSTEM_UID
                || controller.isTrusted();
    }

    private boolean isSafeMediaItem(@Nullable MediaItem item) {
        if (item == null || item.localConfiguration == null) return false;
        Uri uri = item.localConfiguration.uri;
        String scheme = uri.getScheme();
        if ("content".equals(scheme)) {
            return true;
        }
        if ("file".equals(scheme)) {
            String path = uri.getPath();
            if (path == null || path.isEmpty()) return false;
            try {
                String canonical = new File(path).getCanonicalPath();
                String dataDir = getApplicationInfo().dataDir;
                if (dataDir != null && canonical.startsWith(new File(dataDir).getCanonicalPath())) {
                    return false;
                }
                return true;
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }

    @Nullable
    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return isAllowedController(controllerInfo) ? mediaSession : null;
    }

    @Override
    public void onTaskRemoved(@Nullable android.content.Intent rootIntent) {
        if (player == null || !player.getPlayWhenReady() || player.getMediaItemCount() == 0) {
            stopSelf();
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        SleepTimerManager.getInstance().setOnTimerExpiredListener(null);
        if (player != null) {
            if (player.getCurrentMediaItem() != null) {
                long songId = MediaItemMapper.extractSongId(player.getCurrentMediaItem());
                if (songId > 0) {
                    preferenceManager.setLastSongId(songId);
                    preferenceManager.setLastPositionMs(player.getCurrentPosition());
                }
            }
            player.release();
            player = null;
        }
        if (audioEffectsManager != null) {
            audioEffectsManager.release();
            audioEffectsManager = null;
        }
        AudioEngineBridge.getInstance().unregister();
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        super.onDestroy();
    }
}
