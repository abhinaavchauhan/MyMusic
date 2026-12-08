package com.example.mymusic.utils;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses local .lrc lyric files and embedded ID3v2 USLT lyric frames offline.
 */
public final class LyricsParser {

    private static final Pattern LRC_TIMESTAMP_PATTERN =
            Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern METADATA_TAG_PATTERN =
            Pattern.compile("^\\[(ti|ar|al|au|length|by|offset|re|ve):.*\\]$", Pattern.CASE_INSENSITIVE);

    public static final class LyricLine {
        public final long timestampMs;
        public final String text;
        public final boolean isSynced;

        public LyricLine(long timestampMs, String text, boolean isSynced) {
            this.timestampMs = timestampMs;
            this.text = text;
            this.isSynced = isSynced;
        }
    }

    public static final class LyricsResult {
        public final List<LyricLine> lines;
        public final boolean isSynced;
        public final String sourceLabel;

        public LyricsResult(List<LyricLine> lines, boolean isSynced, String sourceLabel) {
            this.lines = lines;
            this.isSynced = isSynced;
            this.sourceLabel = sourceLabel;
        }

        public boolean isEmpty() {
            return lines == null || lines.isEmpty();
        }
    }

    private LyricsParser() {
    }

    /**
     * Attempts to load lyrics from a matching .lrc file first, then embedded ID3v2 USLT tags.
     */
    public static LyricsResult loadLyricsForAudioPath(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) {
            return new LyricsResult(Collections.emptyList(), false, "");
        }
        File audioFile = new File(audioPath);
        if (!audioFile.exists()) {
            return new LyricsResult(Collections.emptyList(), false, "");
        }

        File lrcFile = findAdjacentLrcFile(audioFile);
        if (lrcFile != null) {
            String content = readTextFile(lrcFile);
            if (content != null && !content.trim().isEmpty()) {
                List<LyricLine> parsed = parseLrc(content);
                if (!parsed.isEmpty()) {
                    boolean synced = parsed.get(0).isSynced;
                    return new LyricsResult(parsed, synced, "Local LRC (" + lrcFile.getName() + ")");
                }
            }
        }

        String embedded = readId3v2UsltLyrics(audioFile);
        if (embedded != null && !embedded.trim().isEmpty()) {
            List<LyricLine> parsed = parseLrc(embedded);
            if (!parsed.isEmpty()) {
                boolean synced = parsed.get(0).isSynced;
                return new LyricsResult(parsed, synced, "Embedded Tag");
            }
        }

        return new LyricsResult(Collections.emptyList(), false, "");
    }

    /**
     * Parses LRC-formatted or plain multiline lyrics into ordered LyricLine entries.
     */
    public static List<LyricLine> parseLrc(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<LyricLine> syncedLines = new ArrayList<>();
        List<LyricLine> plainLines = new ArrayList<>();

        String[] rawLines = rawText.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || METADATA_TAG_PATTERN.matcher(trimmed).matches()) {
                continue;
            }
            Matcher matcher = LRC_TIMESTAMP_PATTERN.matcher(trimmed);
            List<Long> timestamps = new ArrayList<>();
            int lastEnd = 0;
            while (matcher.find()) {
                long min = Long.parseLong(matcher.group(1));
                long sec = Long.parseLong(matcher.group(2));
                String fracStr = matcher.group(3);
                long millis = 0L;
                if (fracStr != null) {
                    if (fracStr.length() == 1) {
                        millis = Long.parseLong(fracStr) * 100L;
                    } else if (fracStr.length() == 2) {
                        millis = Long.parseLong(fracStr) * 10L;
                    } else {
                        millis = Long.parseLong(fracStr);
                    }
                }
                timestamps.add(min * 60_000L + sec * 1_000L + millis);
                lastEnd = matcher.end();
            }

            if (!timestamps.isEmpty()) {
                String lyricText = trimmed.substring(lastEnd).trim();
                if (!lyricText.isEmpty()) {
                    for (Long ts : timestamps) {
                        syncedLines.add(new LyricLine(ts, lyricText, true));
                    }
                }
            } else {
                plainLines.add(new LyricLine(-1L, trimmed, false));
            }
        }

        if (!syncedLines.isEmpty()) {
            syncedLines.sort(Comparator.comparingLong(l -> l.timestampMs));
            return syncedLines;
        }
        return plainLines;
    }

    /**
     * Finds the active lyric line index for the given playback position, or -1 if none/unsynced.
     */
    public static int findActiveLineIndex(List<LyricLine> lines, long positionMs) {
        if (lines == null || lines.isEmpty() || !lines.get(0).isSynced) {
            return -1;
        }
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timestampMs <= positionMs) {
                active = i;
            } else {
                break;
            }
        }
        return active;
    }

    private static final long MAX_LRC_FILE_SIZE = 512 * 1024L; // 512 KB max to prevent OOM
    private static final int MAX_LRC_LINES = 5000;

    private static File findAdjacentLrcFile(File audioFile) {
        String name = audioFile.getName();
        int dot = name.lastIndexOf('.');
        String baseName = dot > 0 ? name.substring(0, dot) : name;
        File parent = audioFile.getParentFile();
        if (parent == null) return null;

        File sameDir = new File(parent, baseName + ".lrc");
        if (sameDir.exists() && sameDir.isFile() && isSafeChild(parent, sameDir)) {
            return sameDir;
        }
        File lyricsSubDir = new File(new File(parent, "lyrics"), baseName + ".lrc");
        if (lyricsSubDir.exists() && lyricsSubDir.isFile() && isSafeChild(parent, lyricsSubDir)) {
            return lyricsSubDir;
        }
        File capitalizedSubDir = new File(new File(parent, "Lyrics"), baseName + ".lrc");
        if (capitalizedSubDir.exists() && capitalizedSubDir.isFile() && isSafeChild(parent, capitalizedSubDir)) {
            return capitalizedSubDir;
        }
        return null;
    }

    private static boolean isSafeChild(File parent, File candidate) {
        try {
            String parentCanonical = parent.getCanonicalPath();
            String candidateCanonical = candidate.getCanonicalPath();
            return candidateCanonical.startsWith(parentCanonical + File.separator)
                    || candidateCanonical.equals(parentCanonical);
        } catch (IOException e) {
            return false;
        }
    }

    private static String readTextFile(File file) {
        if (file == null || file.length() > MAX_LRC_FILE_SIZE) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            int count = 0;
            while ((line = reader.readLine()) != null && count < MAX_LRC_LINES) {
                sb.append(line).append('\n');
                count++;
            }
            return sb.toString();
        } catch (IOException ignored) {
            return null;
        }
    }

    /**
     * Reads embedded ID3v2.3 / ID3v2.4 USLT (Unsynchronized Lyrics) frames from MP3 headers.
     */
    private static String readId3v2UsltLyrics(File file) {
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file))) {
            byte[] header = new byte[10];
            if (bis.read(header) != 10) return null;
            if (header[0] != 'I' || header[1] != 'D' || header[2] != '3') return null;

            int versionMajor = header[3] & 0xFF;
            int tagSize = ((header[6] & 0x7F) << 21)
                    | ((header[7] & 0x7F) << 14)
                    | ((header[8] & 0x7F) << 7)
                    | (header[9] & 0x7F);
            if (tagSize <= 0) return null;
            // Cap read size to 1 MB to protect memory
            int toRead = Math.min(tagSize, 1024 * 1024);
            byte[] tagData = new byte[toRead];
            int totalRead = 0;
            while (totalRead < toRead) {
                int r = bis.read(tagData, totalRead, toRead - totalRead);
                if (r < 0) break;
                totalRead += r;
            }

            int pos = 0;
            while (pos + 10 <= totalRead) {
                if (tagData[pos] == 0) break; // padding
                String frameId = new String(tagData, pos, 4, StandardCharsets.US_ASCII);
                int frameSize;
                if (versionMajor == 4) {
                    frameSize = ((tagData[pos + 4] & 0x7F) << 21)
                            | ((tagData[pos + 5] & 0x7F) << 14)
                            | ((tagData[pos + 6] & 0x7F) << 7)
                            | (tagData[pos + 7] & 0x7F);
                } else {
                    frameSize = ((tagData[pos + 4] & 0xFF) << 24)
                            | ((tagData[pos + 5] & 0xFF) << 16)
                            | ((tagData[pos + 6] & 0xFF) << 8)
                            | (tagData[pos + 7] & 0xFF);
                }
                pos += 10;
                if (frameSize <= 0 || pos + frameSize > totalRead) {
                    break;
                }
                if ("USLT".equals(frameId) && frameSize > 4) {
                    return decodeUsltPayload(tagData, pos, frameSize);
                }
                pos += frameSize;
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private static String decodeUsltPayload(byte[] data, int offset, int length) {
        int encoding = data[offset] & 0xFF;
        // Skip encoding (1 byte) + language (3 bytes)
        int cursor = offset + 4;
        int end = offset + length;
        if (cursor >= end) return null;

        Charset charset;
        boolean doubleNull;
        switch (encoding) {
            case 1:
                charset = StandardCharsets.UTF_16;
                doubleNull = true;
                break;
            case 2:
                charset = StandardCharsets.UTF_16BE;
                doubleNull = true;
                break;
            case 3:
                charset = StandardCharsets.UTF_8;
                doubleNull = false;
                break;
            case 0:
            default:
                charset = StandardCharsets.ISO_8859_1;
                doubleNull = false;
                break;
        }

        // Skip content descriptor terminated by null byte(s)
        if (doubleNull) {
            while (cursor + 1 < end) {
                if (data[cursor] == 0 && data[cursor + 1] == 0) {
                    cursor += 2;
                    break;
                }
                cursor += 2;
            }
        } else {
            while (cursor < end) {
                if (data[cursor] == 0) {
                    cursor += 1;
                    break;
                }
                cursor++;
            }
        }
        if (cursor >= end) return null;
        return new String(data, cursor, end - cursor, charset).trim();
    }
}
