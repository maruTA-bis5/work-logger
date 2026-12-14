package net.bis5.worklogger.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.Test;

class FormatTest {

    @Test
    void toHHMMConvertsZonedDateTimeToSystemDefaultTimeZone() {
        ZoneId systemZone = ZoneId.systemDefault();
        ZoneId sourceZone = ZoneOffset.UTC.equals(systemZone) ? ZoneOffset.ofHours(-5) : ZoneOffset.UTC;
        ZonedDateTime input = ZonedDateTime.of(2026, 12, 14, 0, 30, 0, 0, sourceZone);

        String expected = DateTimeFormatter.ofPattern("HH:mm").format(input.withZoneSameInstant(systemZone));
        assertEquals(expected, Format.toHHMM(input));
    }

    @Test
    void toHHMMReturnsNullForNullZonedDateTime() {
        assertNull(Format.toHHMM((ZonedDateTime) null));
    }
}
