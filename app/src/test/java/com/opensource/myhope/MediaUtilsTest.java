package com.opensource.myhope;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MediaUtilsTest {

    @Test
    public void formatTime_handlesMinutesAndHours() {
        assertEquals("0:00", MediaUtils.formatTime(0));
        assertEquals("0:00", MediaUtils.formatTime(-500));
        assertEquals("0:09", MediaUtils.formatTime(9_000));
        assertEquals("3:45", MediaUtils.formatTime(225_000));
        assertEquals("1:02:03", MediaUtils.formatTime(3_723_000));
    }

    @Test
    public void formatSize_formatsKbMbGb() {
        assertEquals("", MediaUtils.formatSize(0));
        assertEquals("1 KB", MediaUtils.formatSize(500));
        assertEquals("512 KB", MediaUtils.formatSize(512 * 1024L));
        assertEquals("2.5 MB", MediaUtils.formatSize((long) (2.5 * 1024 * 1024)));
        assertEquals("1.5 GB", MediaUtils.formatSize((long) (1.5 * 1024 * 1024 * 1024)));
    }
}
