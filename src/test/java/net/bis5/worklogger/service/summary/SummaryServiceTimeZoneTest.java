package net.bis5.worklogger.service.summary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.bis5.worklogger.entity.AttendanceFact;
import net.bis5.worklogger.service.summary.SummaryService.SummaryDay;

class SummaryServiceTimeZoneTest {

    @Test
    void workStartAndEndAreConvertedToSystemDefaultTimeZone() {
        ZoneId systemZone = ZoneId.systemDefault();
        ZoneId sourceZone = ZoneOffset.UTC.equals(systemZone) ? ZoneOffset.ofHours(-5) : ZoneOffset.UTC;

        ZonedDateTime startInSourceZone = ZonedDateTime.of(2026, 12, 14, 0, 30, 0, 0, sourceZone);
        ZonedDateTime endInSourceZone = ZonedDateTime.of(2026, 12, 14, 9, 15, 0, 0, sourceZone);

        var attendance = new AttendanceFact();
        attendance.targetDate = LocalDate.of(2026, 12, 14);
        attendance.workStartAt = startInSourceZone;
        attendance.workEndAt = endInSourceZone;

        var day = new SummaryDay(attendance.targetDate, attendance, List.of(), Map.of());

        assertEquals(systemZone, day.getWorkStartAt().getZone());
        assertEquals(startInSourceZone.toInstant(), day.getWorkStartAt().toInstant());
        assertEquals(systemZone, day.getWorkEndAt().getZone());
        assertEquals(endInSourceZone.toInstant(), day.getWorkEndAt().toInstant());
    }

    @Test
    void nullWorkStartAndEndReturnNull() {
        var day = new SummaryDay(LocalDate.of(2026, 12, 14), null, List.of(), Map.of());

        assertNull(day.getWorkStartAt());
        assertNull(day.getWorkEndAt());
    }
}
