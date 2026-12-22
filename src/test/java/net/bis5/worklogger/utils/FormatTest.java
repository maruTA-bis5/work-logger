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

    @Test
    void toZeroPaddedHHMM_formatsMinutesWithLeadingZeros() {
        assertEquals("00:00", Format.toZeroPaddedHHMM(0));
        assertEquals("00:30", Format.toZeroPaddedHHMM(30));
        assertEquals("00:59", Format.toZeroPaddedHHMM(59));
        assertEquals("01:00", Format.toZeroPaddedHHMM(60));
        assertEquals("02:00", Format.toZeroPaddedHHMM(120));
        assertEquals("10:05", Format.toZeroPaddedHHMM(605));
        assertEquals("100:00", Format.toZeroPaddedHHMM(6000));
    }

    @Test
    void toZeroPaddedHHMM_formatsNegativeMinutesWithLeadingMinus() {
        assertEquals("-00:05", Format.toZeroPaddedHHMM(-5));
        assertEquals("-00:30", Format.toZeroPaddedHHMM(-30));
        assertEquals("-01:30", Format.toZeroPaddedHHMM(-90));
    }

    @Test
    void toHHMM_keepsExistingNonZeroPaddedFormat() {
        assertEquals("0:00", Format.toHHMM(0));
        assertEquals("0:30", Format.toHHMM(30));
        assertEquals("2:00", Format.toHHMM(120));
        assertEquals("10:05", Format.toHHMM(605));
    }
}
