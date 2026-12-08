package com.example.mymusic.utils;

import android.content.ContentUris;
import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Extracts real amplitude peaks from local audio files via MediaExtractor/MediaCodec
 * and caches normalized bar arrays on disk per song ID.
 */
public final class WaveformExtractor {

    public static final int DEFAULT_BAR_COUNT = 96;
    private static final ExecutorService extractorExecutor = Executors.newSingleThreadExecutor();
    private static volatile long latestRequestedSongId = -1L;

    public interface Callback {
        void onWaveformReady(long songId, float[] bars);
    }

    private WaveformExtractor() {
    }

    /**
     * Asynchronously loads cached waveform bars or decodes the audio file on a background thread.
     */
    public static void extractAsync(Context context, long songId, String filePath, Callback callback) {
        latestRequestedSongId = songId;
        Context appContext = context.getApplicationContext();
        extractorExecutor.execute(() -> {
            float[] cached = loadFromCache(appContext, songId);
            if (cached != null) {
                if (callback != null) callback.onWaveformReady(songId, cached);
                return;
            }
            // Skip expensive MediaCodec decode if user already switched to a newer track
            if (latestRequestedSongId != songId) {
                return;
            }
            float[] extracted = extractFromAudioSource(appContext, songId, filePath, DEFAULT_BAR_COUNT);
            if (extracted != null) {
                saveToCache(appContext, songId, extracted);
                if (callback != null && latestRequestedSongId == songId) {
                    callback.onWaveformReady(songId, extracted);
                }
            }
        });
    }

    /**
     * Decodes sampled PCM windows across the audio track to build normalized peak bars [0.14..1.0].
     */
    public static float[] extractFromAudioFile(String filePath, int barCount) {
        return extractFromAudioSource(null, -1L, filePath, barCount);
    }

    private static float[] extractFromAudioSource(Context context, long songId, String filePath, int barCount) {
        boolean hasFile = false;
        if (filePath != null && !filePath.trim().isEmpty()) {
            File file = new File(filePath);
            hasFile = file.exists() && file.isFile() && file.canRead()
                    && file.length() > 0 && file.length() <= 2_000_000_000L;
        }
        if (!hasFile && (context == null || songId <= 0)) {
            return null;
        }
        int safeBars = Math.max(16, Math.min(512, barCount));

        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            boolean sourceSet = false;
            if (hasFile) {
                try {
                    extractor.setDataSource(filePath);
                    sourceSet = true;
                } catch (Exception ignored) {
                }
            }
            if (!sourceSet && context != null && songId > 0) {
                Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId);
                extractor.setDataSource(context, uri, null);
                sourceSet = true;
            }
            if (!sourceSet) return null;
            int audioTrackIndex = -1;
            MediaFormat audioFormat = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    audioTrackIndex = i;
                    audioFormat = format;
                    break;
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null;

            extractor.selectTrack(audioTrackIndex);
            long durationUs = audioFormat.containsKey(MediaFormat.KEY_DURATION)
                    ? audioFormat.getLong(MediaFormat.KEY_DURATION)
                    : 0L;
            String mime = audioFormat.getString(MediaFormat.KEY_MIME);
            if (mime == null) return null;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(audioFormat, null, null, 0);
            codec.start();

            float[] peaks = new float[safeBars];
            if (durationUs > 0) {
                // Sample one short decode window per bar across track duration for low CPU/battery usage
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                for (int bar = 0; bar < safeBars; bar++) {
                    long targetUs = (durationUs * bar) / safeBars;
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                    codec.flush();

                    float barPeak = decodeWindowPeak(extractor, codec, info, 4);
                    peaks[bar] = barPeak;
                }
            } else {
                // Sequential fallback if container doesn't report duration
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                for (int bar = 0; bar < safeBars; bar++) {
                    peaks[bar] = decodeWindowPeak(extractor, codec, info, 2);
                }
            }

            normalizePeaks(peaks);
            return peaks;
        } catch (Exception e) {
            return null;
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                try {
                    codec.release();
                } catch (Exception ignored) {
                }
            }
            try {
                extractor.release();
            } catch (Exception ignored) {
            }
        }
    }

    private static float decodeWindowPeak(MediaExtractor extractor, MediaCodec codec,
                                          MediaCodec.BufferInfo info, int maxFrames) {
        float peak = 0f;
        int framesDecoded = 0;
        boolean inputDone = false;
        int attempts = 0;

        while (framesDecoded < maxFrames && attempts < 16) {
            attempts++;
            if (!inputDone) {
                int inIdx = codec.dequeueInputBuffer(5000);
                if (inIdx >= 0) {
                    ByteBuffer inBuf = codec.getInputBuffer(inIdx);
                    if (inBuf != null) {
                        int sampleSize = extractor.readSampleData(inBuf, 0);
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
            }

            int outIdx = codec.dequeueOutputBuffer(info, 5000);
            if (outIdx >= 0) {
                ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
                if (outBuf != null && info.size > 0) {
                    outBuf.position(info.offset);
                    outBuf.limit(info.offset + info.size);
                    ByteBuffer slice = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN);
                    int pcmEncoding = AudioFormat.ENCODING_PCM_16BIT;
                    try {
                        MediaFormat outFmt = codec.getOutputFormat();
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING);
                        }
                    } catch (Exception ignored) {
                    }
                    if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                        int sampleCount = slice.remaining() / 4;
                        for (int s = 0; s < sampleCount; s += 4) {
                            float norm = Math.abs(slice.getFloat(s * 4));
                            if (norm > peak) peak = Math.min(1f, norm);
                        }
                    } else if (pcmEncoding == AudioFormat.ENCODING_PCM_8BIT) {
                        int sampleCount = slice.remaining();
                        for (int s = 0; s < sampleCount; s += 4) {
                            float norm = Math.abs((slice.get(s) & 0xFF) - 128) / 128f;
                            if (norm > peak) peak = norm;
                        }
                    } else {
                        int sampleCount = slice.remaining() / 2;
                        for (int s = 0; s < sampleCount; s += 4) {
                            short sample = slice.getShort(s * 2);
                            float norm = Math.abs(sample) / 32768f;
                            if (norm > peak) peak = norm;
                        }
                    }
                    framesDecoded++;
                }
                codec.releaseOutputBuffer(outIdx, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break;
                }
            }
        }
        return peak;
    }

    public static void normalizePeaks(float[] peaks) {
        if (peaks == null || peaks.length == 0) return;
        float max = 0f;
        for (float p : peaks) {
            if (p > max) max = p;
        }
        if (max <= 0.001f) {
            for (int i = 0; i < peaks.length; i++) {
                peaks[i] = 0.25f;
            }
            return;
        }
        for (int i = 0; i < peaks.length; i++) {
            float normalized = peaks[i] / max;
            peaks[i] = Math.max(0.14f, Math.min(1.0f, normalized));
        }
    }

    private static File getCacheFile(Context context, long songId) {
        File dir = new File(context.getCacheDir(), "waveforms");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, songId + ".wf");
    }

    private static float[] loadFromCache(Context context, long songId) {
        File file = getCacheFile(context, songId);
        if (!file.exists()) return null;
        try (DataInputStream dis = new DataInputStream(new FileInputStream(file))) {
            int len = dis.readInt();
            if (len <= 0 || len > 512) return null;
            float[] bars = new float[len];
            for (int i = 0; i < len; i++) {
                bars[i] = dis.readFloat();
            }
            return bars;
        } catch (IOException e) {
            return null;
        }
    }

    private static void saveToCache(Context context, long songId, float[] bars) {
        File file = getCacheFile(context, songId);
        try (DataOutputStream dos = new DataOutputStream(new FileOutputStream(file))) {
            dos.writeInt(bars.length);
            for (float bar : bars) {
                dos.writeFloat(bar);
            }
        } catch (IOException ignored) {
        }
    }
}
