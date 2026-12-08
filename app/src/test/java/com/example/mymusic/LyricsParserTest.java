package com.example.mymusic;

import com.example.mymusic.utils.LyricsParser;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LyricsParserTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void parseLrc_parsesSyncedLinesSortedAndSkipsMetadata() {
        String raw = "[ti:Test Song]\n"
                + "[ar:Test Artist]\n"
                + "[00:15.50]Second line\n"
                + "[00:05.00][00:25.00]Repeated chorus\n";

        List<LyricsParser.LyricLine> lines = LyricsParser.parseLrc(raw);
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).isSynced);
        assertEquals(5_000L, lines.get(0).timestampMs);
        assertEquals("Repeated chorus", lines.get(0).text);
        assertEquals(15_500L, lines.get(1).timestampMs);
        assertEquals("Second line", lines.get(1).text);
        assertEquals(25_000L, lines.get(2).timestampMs);
    }

    @Test
    public void parseLrc_fallsBackToPlainLinesWhenUnsynced() {
        List<LyricsParser.LyricLine> lines = LyricsParser.parseLrc("Line one\nLine two");
        assertEquals(2, lines.size());
        assertFalse(lines.get(0).isSynced);
        assertEquals("Line one", lines.get(0).text);
        assertEquals(-1, LyricsParser.findActiveLineIndex(lines, 5000));
    }

    @Test
    public void findActiveLineIndex_selectsLatestLineNotExceedingPosition() {
        List<LyricsParser.LyricLine> lines = LyricsParser.parseLrc(
                "[00:05.00]First\n[00:12.00]Second\n[00:20.00]Third");
        assertEquals(-1, LyricsParser.findActiveLineIndex(lines, 1_000));
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 5_000));
        assertEquals(1, LyricsParser.findActiveLineIndex(lines, 18_000));
        assertEquals(2, LyricsParser.findActiveLineIndex(lines, 30_000));
    }

    @Test
    public void loadLyricsForAudioPath_readsAdjacentLrcFile() throws Exception {
        File mp3 = tempFolder.newFile("track.mp3");
        File lrc = tempFolder.newFile("track.lrc");
        try (FileOutputStream fos = new FileOutputStream(lrc)) {
            fos.write("[00:01.00]Hello offline lyrics".getBytes(StandardCharsets.UTF_8));
        }

        LyricsParser.LyricsResult res = LyricsParser.loadLyricsForAudioPath(mp3.getAbsolutePath());
        assertFalse(res.isEmpty());
        assertTrue(res.isSynced);
        assertEquals("Hello offline lyrics", res.lines.get(0).text);
    }

    @Test
    public void loadLyricsForAudioPath_readsEmbeddedId3v2UsltFrame() throws Exception {
        File mp3 = tempFolder.newFile("embedded.mp3");
        byte[] textBytes = "Embedded lyric line".getBytes(StandardCharsets.UTF_8);
        // USLT payload: encoding(3=UTF-8), lang("eng"), descriptor null(0), lyrics text
        ByteArrayOutputStream framePayload = new ByteArrayOutputStream();
        framePayload.write(3);
        framePayload.write("eng".getBytes(StandardCharsets.US_ASCII));
        framePayload.write(0);
        framePayload.write(textBytes);
        byte[] payload = framePayload.toByteArray();

        int frameSize = payload.length;
        int tagSize = 10 + frameSize;

        ByteArrayOutputStream id3 = new ByteArrayOutputStream();
        id3.write("ID3".getBytes(StandardCharsets.US_ASCII));
        id3.write(3); // v2.3
        id3.write(0);
        id3.write(0);
        id3.write(syncSafe(tagSize));
        id3.write("USLT".getBytes(StandardCharsets.US_ASCII));
        id3.write(new byte[]{
                (byte) ((frameSize >> 24) & 0xFF),
                (byte) ((frameSize >> 16) & 0xFF),
                (byte) ((frameSize >> 8) & 0xFF),
                (byte) (frameSize & 0xFF)
        });
        id3.write(0);
        id3.write(0);
        id3.write(payload);

        try (FileOutputStream fos = new FileOutputStream(mp3)) {
            fos.write(id3.toByteArray());
        }

        LyricsParser.LyricsResult res = LyricsParser.loadLyricsForAudioPath(mp3.getAbsolutePath());
        assertFalse(res.isEmpty());
        assertEquals("Embedded Tag", res.sourceLabel);
        assertEquals("Embedded lyric line", res.lines.get(0).text);
    }

    private static byte[] syncSafe(int value) {
        return new byte[]{
                (byte) ((value >> 21) & 0x7F),
                (byte) ((value >> 14) & 0x7F),
                (byte) ((value >> 7) & 0x7F),
                (byte) (value & 0x7F)
        };
    }
}
