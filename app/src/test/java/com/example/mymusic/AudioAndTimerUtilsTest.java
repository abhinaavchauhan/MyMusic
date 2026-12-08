package com.example.mymusic;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.example.mymusic.audio.LiveVisualizerProcessor;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.utils.SleepTimerManager;
import com.example.mymusic.utils.WaveformExtractor;

import org.junit.Rule;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AudioAndTimerUtilsTest {

    @Rule
    public InstantTaskExecutorRule instantRule = new InstantTaskExecutorRule();

    @Test
    public void sleepTimer_tracksEndOfTrackAndCancel() {
        SleepTimerManager timer = new SleepTimerManager();
        assertFalse(timer.isActive());

        timer.setStopAtEndOfTrack(true);
        assertTrue(timer.isActive());
        assertTrue(timer.consumeEndOfTrackStop());
        assertFalse(timer.consumeEndOfTrackStop());

        timer.startTimer(60_000L);
        assertTrue(timer.isActive());
        assertEquals(Long.valueOf(60_000L), timer.getRemainingMs().getValue());
        timer.cancel();
        assertFalse(timer.isActive());
    }

    @Test
    public void waveformExtractor_normalizesPeaksWithinBounds() {
        float[] peaks = {0f, 0.25f, 0.5f, 1.0f};
        WaveformExtractor.normalizePeaks(peaks);
        assertEquals(0.14f, peaks[0], 0.001f);
        assertEquals(0.25f, peaks[1], 0.001f);
        assertEquals(1.0f, peaks[3], 0.001f);

        float[] silent = {0f, 0f};
        WaveformExtractor.normalizePeaks(silent);
        assertEquals(0.25f, silent[0], 0.001f);
    }

    @Test
    public void playlistWithDetails_fallsBackToFirstSongArtwork() {
        PlaylistWithDetails details = new PlaylistWithDetails();
        details.artworkUri = null;
        details.firstSongArtworkUri = "content://art/1";
        assertEquals("content://art/1", details.getDisplayArtworkUri());

        details.artworkUri = "content://custom/2";
        assertEquals("content://custom/2", details.getDisplayArtworkUri());
    }

    @Test
    public void liveVisualizerProcessor_computesNonZeroBarsForPcmSignal() {
        LiveVisualizerProcessor processor = new LiveVisualizerProcessor();
        processor.flush(44100, 2, androidx.media3.common.C.ENCODING_PCM_16BIT);

        final float[][] captured = new float[1][];
        processor.setListener(amps -> captured[0] = amps);

        int frames = 128;
        ByteBuffer buf = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames * 2; i++) {
            buf.putShort((short) 16000);
        }
        buf.flip();
        processor.handleBuffer(buf);

        assertTrue(captured[0] != null && captured[0].length == LiveVisualizerProcessor.BAR_COUNT);
        assertTrue(captured[0][0] > 0f);
    }
}
