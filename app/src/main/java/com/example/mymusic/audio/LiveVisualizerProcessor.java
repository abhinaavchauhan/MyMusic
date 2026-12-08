package com.example.mymusic.audio;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Captures real PCM audio buffers from ExoPlayer via TeeAudioProcessor without requiring
 * RECORD_AUDIO permission, computing smoothed 32-band energy magnitudes for AudioVisualizer.
 */
@OptIn(markerClass = UnstableApi.class)
public class LiveVisualizerProcessor implements TeeAudioProcessor.AudioBufferSink {

    public static final int BAR_COUNT = 32;
    private static final long MIN_DISPATCH_INTERVAL_MS = 33L; // ~30 fps cap

    public interface OnAmplitudesListener {
        void onAmplitudes(float[] amplitudes);
    }

    private volatile OnAmplitudesListener listener;
    private volatile boolean enabled = true;
    private int channelCount = 2;
    private int encoding = C.ENCODING_PCM_16BIT;
    private long lastDispatchMs = 0L;
    private final float[] smoothedBars = new float[BAR_COUNT];
    private final float[] outputBuffer = new float[BAR_COUNT];

    public void setListener(OnAmplitudesListener listener) {
        this.listener = listener;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            for (int i = 0; i < BAR_COUNT; i++) {
                smoothedBars[i] = 0f;
            }
            OnAmplitudesListener l = this.listener;
            if (l != null) {
                l.onAmplitudes(new float[BAR_COUNT]);
            }
        }
    }

    @Override
    public void flush(int sampleRateHz, int channelCount, int encoding) {
        this.channelCount = Math.max(1, channelCount);
        this.encoding = encoding;
    }

    @Override
    public void handleBuffer(ByteBuffer buffer) {
        OnAmplitudesListener activeListener = this.listener;
        int bytesPerSample = getBytesPerSample(encoding);
        if (!enabled || activeListener == null || bytesPerSample <= 0) {
            return;
        }
        long now = System.nanoTime() / 1_000_000L;
        if (lastDispatchMs != 0L && now - lastDispatchMs < MIN_DISPATCH_INTERVAL_MS) {
            return;
        }
        lastDispatchMs = now;

        int remaining = buffer.remaining();
        int bytesPerFrame = bytesPerSample * channelCount;
        int totalFrames = remaining / bytesPerFrame;
        if (totalFrames < BAR_COUNT) {
            return;
        }

        ByteBuffer readCopy = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN);
        int basePos = readCopy.position();
        int limit = readCopy.limit();
        int framesPerBar = Math.max(1, totalFrames / BAR_COUNT);

        for (int bar = 0; bar < BAR_COUNT; bar++) {
            int startFrame = bar * framesPerBar;
            int endFrame = Math.min(totalFrames, startFrame + framesPerBar);
            double sumSquares = 0.0;
            int count = 0;

            for (int f = startFrame; f < endFrame; f += 2) {
                int byteOffset = basePos + f * bytesPerFrame;
                if (byteOffset + bytesPerSample > limit) break;
                double norm = readNormalizedSample(readCopy, byteOffset, encoding);
                sumSquares += norm * norm;
                count++;
            }

            float rms = count > 0 ? (float) Math.sqrt(sumSquares / count) : 0f;
            // Boost quiet passages slightly and add gentle spectral tilt across bars
            float boosted = (float) Math.min(1.0, Math.pow(rms * 2.4, 0.78));
            smoothedBars[bar] = smoothedBars[bar] * 0.45f + boosted * 0.55f;
            outputBuffer[bar] = smoothedBars[bar];
        }

        activeListener.onAmplitudes(outputBuffer);
    }

    private static int getBytesPerSample(int pcmEncoding) {
        switch (pcmEncoding) {
            case C.ENCODING_PCM_8BIT:
                return 1;
            case C.ENCODING_PCM_16BIT:
                return 2;
            case C.ENCODING_PCM_24BIT:
                return 3;
            case C.ENCODING_PCM_32BIT:
            case C.ENCODING_PCM_FLOAT:
                return 4;
            default:
                return -1;
        }
    }

    private static double readNormalizedSample(ByteBuffer buf, int offset, int pcmEncoding) {
        switch (pcmEncoding) {
            case C.ENCODING_PCM_8BIT:
                return ((buf.get(offset) & 0xFF) - 128) / 128.0;
            case C.ENCODING_PCM_16BIT:
                return buf.getShort(offset) / 32768.0;
            case C.ENCODING_PCM_24BIT: {
                int b0 = buf.get(offset) & 0xFF;
                int b1 = buf.get(offset + 1) & 0xFF;
                int b2 = buf.get(offset + 2);
                int sample24 = (b2 << 16) | (b1 << 8) | b0;
                return sample24 / 8388608.0;
            }
            case C.ENCODING_PCM_32BIT:
                return buf.getInt(offset) / 2147483648.0;
            case C.ENCODING_PCM_FLOAT:
                return Math.max(-1.0, Math.min(1.0, buf.getFloat(offset)));
            default:
                return 0.0;
        }
    }
}
