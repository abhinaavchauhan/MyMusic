package com.example.mymusic;

import com.example.mymusic.utils.TimeUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TimeUtilsTest {

    @Test
    public void formatDuration_handlesZeroNegativeMinutesAndHours() {
        assertEquals("0:00", TimeUtils.formatDuration(-500));
        assertEquals("0:00", TimeUtils.formatDuration(0));
        assertEquals("0:09", TimeUtils.formatDuration(9_000));
        assertEquals("3:45", TimeUtils.formatDuration(225_000));
        assertEquals("1:02:05", TimeUtils.formatDuration(3_725_000));
    }

    @Test
    public void formatRemaining_computesNegativeRemainingTime() {
        assertEquals("-2:00", TimeUtils.formatRemaining(60_000, 180_000));
        assertEquals("-0:00", TimeUtils.formatRemaining(200_000, 180_000));
    }

    @Test
    public void formatCountdown_roundsUpSeconds() {
        assertEquals("00:00", TimeUtils.formatCountdown(0));
        assertEquals("00:01", TimeUtils.formatCountdown(200));
        assertEquals("05:00", TimeUtils.formatCountdown(300_000));
        assertEquals("1:00:00", TimeUtils.formatCountdown(3_600_000));
    }

    @Test
    public void getGreeting_coversAllPeriodsOfDay() {
        assertEquals("Good Morning,", TimeUtils.getGreeting(6));
        assertEquals("Good Afternoon,", TimeUtils.getGreeting(13));
        assertEquals("Good Evening,", TimeUtils.getGreeting(19));
        assertEquals("Good Night,", TimeUtils.getGreeting(23));
        assertEquals("Good Night,", TimeUtils.getGreeting(2));
    }

    @Test
    public void formatFileSize_formatsBytesKbMb() {
        assertEquals("0 B", TimeUtils.formatFileSize(0));
        assertEquals("512 B", TimeUtils.formatFileSize(512));
        assertEquals("2.0 KB", TimeUtils.formatFileSize(2048));
        assertEquals("3.50 MB", TimeUtils.formatFileSize((long) (3.5 * 1024 * 1024)));
    }
}
