package com.example.mymusic.utils;

import java.util.Calendar;
import java.util.Locale;

/**
 * Formatting and time-related utility helpers for UI and playback timers.
 */
public final class TimeUtils {

    private TimeUtils() {
    }

    /**
     * Formats milliseconds into "m:ss" or "h:mm:ss" when duration is at least 1 hour.
     */
    public static String formatDuration(long durationMs) {
        if (durationMs <= 0) {
            return "0:00";
        }
        long totalSeconds = durationMs / 1000L;
        long seconds = totalSeconds % 60L;
        long minutes = (totalSeconds / 60L) % 60L;
        long hours = totalSeconds / 3600L;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }

    /**
     * Formats remaining playback duration as "-m:ss" or "-h:mm:ss".
     */
    public static String formatRemaining(long positionMs, long durationMs) {
        long remaining = Math.max(0L, durationMs - Math.max(0L, positionMs));
        return "-" + formatDuration(remaining);
    }

    /**
     * Formats a countdown duration (for sleep timer) as "mm:ss" or "h:mm:ss".
     */
    public static String formatCountdown(long remainingMs) {
        if (remainingMs <= 0) {
            return "00:00";
        }
        long totalSeconds = (remainingMs + 999L) / 1000L;
        long seconds = totalSeconds % 60L;
        long minutes = (totalSeconds / 60L) % 60L;
        long hours = totalSeconds / 3600L;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    /**
     * Returns a greeting appropriate for the current local hour.
     */
    public static String getGreeting() {
        return getGreeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
    }

    /**
     * Returns a greeting for a 24-hour clock hour (0-23).
     */
    public static String getGreeting(int hourOfDay) {
        if (hourOfDay >= 5 && hourOfDay < 12) {
            return "Good Morning,";
        } else if (hourOfDay >= 12 && hourOfDay < 17) {
            return "Good Afternoon,";
        } else if (hourOfDay >= 17 && hourOfDay < 22) {
            return "Good Evening,";
        } else {
            return "Good Night,";
        }
    }

    /**
     * Formats a file byte count into a human-readable string.
     */
    public static String formatFileSize(long bytes) {
        if (bytes <= 0) {
            return "0 B";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.US, "%.2f MB", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB", gb);
    }
}
