package com.fcc.bms.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class DateUtil {
    private DateUtil() { }

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Parses SQLite's "yyyy-MM-dd HH:mm:ss" timestamps. */
    public static LocalDateTime parse(String text) {
        return LocalDateTime.parse(text.trim().replace(' ', 'T'));
    }

    public static String format(LocalDateTime time) {
        return time == null ? "" : DISPLAY.format(time);
    }
}
