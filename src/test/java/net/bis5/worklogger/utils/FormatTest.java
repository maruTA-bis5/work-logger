package net.bis5.worklogger.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FormatTest {

    private Locale previousFormatLocale;

    @BeforeEach
    void saveFormatLocale() {
        previousFormatLocale = Locale.getDefault(Locale.Category.FORMAT);
    }

    @AfterEach
    void restoreFormatLocale() {
        Locale.setDefault(Locale.Category.FORMAT, previousFormatLocale);
    }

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
        Locale.setDefault(Locale.Category.FORMAT, Locale.ROOT);
        assertEquals("00:00", Format.toZeroPaddedHHMM(0));
        assertEquals("00:30", Format.toZeroPaddedHHMM(30));
        assertEquals("00:59", Format.toZeroPaddedHHMM(59));
        assertEquals("01:00", Format.toZeroPaddedHHMM(60));
        assertEquals("02:00", Format.toZeroPaddedHHMM(120));
        assertEquals("10:05", Format.toZeroPaddedHHMM(605));
        assertEquals("100:00", Format.toZeroPaddedHHMM(6000));
    }

    @Test
    void toZeroPaddedHHMM_usesAsciiDigitsRegardlessOfFormatLocale() {
        Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG"));
        assertEquals("00:05", Format.toZeroPaddedHHMM(5));
        assertEquals("-01:30", Format.toZeroPaddedHHMM(-90));
    }

    @Test
    void toZeroPaddedHHMM_formatsNegativeMinutesWithLeadingMinus() {
        Locale.setDefault(Locale.Category.FORMAT, Locale.ROOT);
        assertEquals("-00:05", Format.toZeroPaddedHHMM(-5));
        assertEquals("-00:30", Format.toZeroPaddedHHMM(-30));
        assertEquals("-01:30", Format.toZeroPaddedHHMM(-90));
    }

    @Test
    void toHHMM_keepsExistingNonZeroPaddedFormat() {
        Locale.setDefault(Locale.Category.FORMAT, Locale.ROOT);
        assertEquals("0:00", Format.toHHMM(0));
        assertEquals("0:30", Format.toHHMM(30));
        assertEquals("2:00", Format.toHHMM(120));
        assertEquals("10:05", Format.toHHMM(605));
    }
}
