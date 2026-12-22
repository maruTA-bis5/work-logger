package net.bis5.worklogger.service.summary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.panache.mock.PanacheMock;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import net.bis5.worklogger.entity.BreakFact;
import net.bis5.worklogger.entity.BreakKind;
import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.TaskManhourFact;
import net.bis5.worklogger.entity.WorkUser;
import net.bis5.worklogger.service.summary.SummaryService.DailyWorkDetail;

@QuarkusTest
class SummaryServiceDailyDetailTest {

    private static final ZoneId SYSTEM_ZONE = ZoneId.systemDefault();
    private static final LocalDate TARGET_DATE = LocalDate.of(2026, 12, 22);

    @Inject
    SummaryService injectedSummaryService;

    @Inject
    EntityManager entityManager;

    private SummaryService summaryService;
    private WorkUser user;

    @BeforeEach
    void setUp() {
        summaryService = new SummaryService();
        user = new WorkUser();
        user.id = 1L;
        user.userName = "user";
    }

    @AfterEach
    void tearDown() {
        PanacheMock.reset();
    }

    private ZonedDateTime at(int hour, int min) {
        return TARGET_DATE.atTime(hour, min).atZone(SYSTEM_ZONE);
    }

    private Task createTask(long id, String code, String name) {
        Task task = new Task();
        task.id = id;
        task.taskCode = code;
        task.taskName = name;
        return task;
    }

    private TaskManhourFact createManhour(Task task, ZonedDateTime start, ZonedDateTime end, int totalMins) {
        TaskManhourFact fact = new TaskManhourFact();
        fact.task = task;
        fact.targetDate = TARGET_DATE;
        fact.workStartAt = start;
        fact.workEndAt = end;
        fact.totalMins = totalMins;
        return fact;
    }

    private BreakFact createBreak(BreakKind kind, ZonedDateTime start, ZonedDateTime end, int totalMins) {
        BreakFact fact = new BreakFact();
        fact.user = user;
        fact.targetDate = TARGET_DATE;
        fact.breakKind = kind;
        fact.breakStartAt = start;
        fact.breakEndAt = end;
        fact.totalMins = totalMins;
        return fact;
    }

    @Test
    void loadDailyWorkDetails_convertsStartAndEndToSystemDefaultTimeZone() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        ZoneId sourceZone = ZoneOffset.UTC.equals(SYSTEM_ZONE) ? ZoneOffset.ofHours(-5) : ZoneOffset.UTC;
        ZonedDateTime taskStart = ZonedDateTime.of(2026, 12, 22, 1, 0, 0, 0, sourceZone);
        ZonedDateTime taskEnd = ZonedDateTime.of(2026, 12, 22, 3, 0, 0, 0, sourceZone);
        ZonedDateTime breakStart = ZonedDateTime.of(2026, 12, 22, 3, 0, 0, 0, sourceZone);
        ZonedDateTime breakEnd = ZonedDateTime.of(2026, 12, 22, 4, 0, 0, 0, sourceZone);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, taskStart, taskEnd, 120)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.LUNCH, breakStart, breakEnd, 60)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, taskEnd.plusHours(5));

        assertEquals(2, details.size());
        assertEquals(SYSTEM_ZONE, details.get(0).getStartAt().getZone());
        assertEquals(taskStart.toInstant(), details.get(0).getStartAt().toInstant());
        assertEquals(SYSTEM_ZONE, details.get(0).getEndAt().getZone());
        assertEquals(taskEnd.toInstant(), details.get(0).getEndAt().toInstant());

        assertEquals(SYSTEM_ZONE, details.get(1).getStartAt().getZone());
        assertEquals(breakStart.toInstant(), details.get(1).getStartAt().toInstant());
        assertEquals(SYSTEM_ZONE, details.get(1).getEndAt().getZone());
        assertEquals(breakEnd.toInstant(), details.get(1).getEndAt().toInstant());
    }

    @Test
    void loadDailyWorkDetails_interleavesTasksAndBreaksChronologically() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task taskA = createTask(1L, "PRJ-A", "プロジェクトA");
        Task taskB = createTask(2L, "MTG", "面談");

        List<TaskManhourFact> manhours = List.of(
            createManhour(taskB, at(13, 0), at(13, 30), 30),
            createManhour(taskA, at(10, 0), at(12, 0), 120)
        );
        List<BreakFact> breaks = List.of(
            createBreak(BreakKind.PRIVATE_OUT, at(15, 0), at(15, 45), 45),
            createBreak(BreakKind.LUNCH, at(12, 0), at(13, 0), 60),
            createBreak(BreakKind.BREAK, at(14, 0), at(14, 15), 15)
        );

        PanacheMock.doReturn(manhours).when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(breaks).when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(17, 0));

        assertEquals(5, details.size());

        assertEquals(at(10, 0), details.get(0).getStartAt());
        assertEquals(at(12, 0), details.get(0).getEndAt());
        assertEquals("PRJ-A: プロジェクトA", details.get(0).getTaskLabel());
        assertEquals(120, details.get(0).getDurationMins());

        assertEquals(at(12, 0), details.get(1).getStartAt());
        assertEquals(at(13, 0), details.get(1).getEndAt());
        assertEquals("昼休み", details.get(1).getTaskLabel());
        assertEquals(60, details.get(1).getDurationMins());

        assertEquals(at(13, 0), details.get(2).getStartAt());
        assertEquals(at(13, 30), details.get(2).getEndAt());
        assertEquals("MTG: 面談", details.get(2).getTaskLabel());
        assertEquals(30, details.get(2).getDurationMins());

        assertEquals(at(14, 0), details.get(3).getStartAt());
        assertEquals(at(14, 15), details.get(3).getEndAt());
        assertEquals("休憩", details.get(3).getTaskLabel());
        assertEquals(15, details.get(3).getDurationMins());

        assertEquals(at(15, 0), details.get(4).getStartAt());
        assertEquals(at(15, 45), details.get(4).getEndAt());
        assertEquals("私用外出", details.get(4).getTaskLabel());
        assertEquals(45, details.get(4).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_calculatesElapsedMinsForTodaysInProgressRecords() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(10, 0), null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.BREAK, at(11, 15), null, 0)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(11, 50));

        assertEquals(2, details.size());
        assertNull(details.get(0).getEndAt());
        assertEquals(110, details.get(0).getDurationMins());
        assertNull(details.get(1).getEndAt());
        assertEquals(35, details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_returnsNullDurationForPastDayUnclosedRecords() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(10, 0), null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.BREAK, at(11, 15), null, 0)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        ZonedDateTime nextDay = TARGET_DATE.plusDays(1).atTime(9, 0).atZone(SYSTEM_ZONE);
        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, nextDay);

        assertEquals(2, details.size());
        assertNull(details.get(0).getEndAt());
        assertNull(details.get(0).getDurationMins());
        assertNull(details.get(1).getEndAt());
        assertNull(details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_clampsNegativeElapsedMinsToZero() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(12, 0), null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.LUNCH, at(12, 30), null, 0)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(11, 55));

        assertEquals(2, details.size());
        assertEquals(0, details.get(0).getDurationMins());
        assertEquals(0, details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_returnsEmptyListWhenNoRecords() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        PanacheMock.doReturn(List.of()).when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of()).when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(17, 0));

        assertTrue(details.isEmpty());
    }

    @Test
    void loadDailyWorkDetails_tieBreaksByEndAtThenTaskLabel() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task taskA = createTask(1L, "A", "Alpha");
        Task taskB = createTask(2L, "B", "Beta");

        PanacheMock.doReturn(List.of(
            createManhour(taskA, at(10, 0), null, 0),
            createManhour(taskB, at(10, 0), at(10, 30), 30),
            createManhour(taskA, at(10, 0), at(10, 30), 30),
            createManhour(taskA, at(10, 0), at(11, 0), 60)
        )).when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of())
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(12, 0));

        assertEquals(4, details.size());
        assertEquals(at(10, 30), details.get(0).getEndAt());
        assertEquals("A: Alpha", details.get(0).getTaskLabel());
        assertEquals(at(10, 30), details.get(1).getEndAt());
        assertEquals("B: Beta", details.get(1).getTaskLabel());
        assertEquals(at(11, 0), details.get(2).getEndAt());
        assertNull(details.get(3).getEndAt());
        assertEquals(120, details.get(3).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_handlesNullStartAtLastWithZeroElapsed() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(
            createManhour(task, null, null, 0),
            createManhour(task, at(10, 0), at(10, 30), 30)
        )).when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of())
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(12, 0));

        assertEquals(2, details.size());
        assertEquals(at(10, 0), details.get(0).getStartAt());
        assertNull(details.get(1).getStartAt());
        assertEquals(0, details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_handlesOvernightCompletedWork() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        ZonedDateTime nextDay01 = TARGET_DATE.plusDays(1).atTime(1, 0).atZone(SYSTEM_ZONE);
        PanacheMock.doReturn(List.of(
            createManhour(task, at(23, 0), nextDay01, 120)
        )).when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of())
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, nextDay01);

        assertEquals(1, details.size());
        assertEquals(120, details.get(0).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_truncatesSubMinuteSeconds() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        ZonedDateTime start = at(10, 0);
        PanacheMock.doReturn(List.of(createManhour(task, start, null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of())
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        assertEquals(0, summaryService.loadDailyWorkDetails(user, TARGET_DATE, start.plusSeconds(59)).get(0).getDurationMins());
        assertEquals(1, summaryService.loadDailyWorkDetails(user, TARGET_DATE, start.plusSeconds(119)).get(0).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_clampsNegativeCompletedTotalMinsToZero() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(10, 0), at(9, 30), -30)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.BREAK, at(11, 0), at(10, 45), -15)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(17, 0));

        assertEquals(2, details.size());
        assertEquals(0, details.get(0).getDurationMins());
        assertEquals(0, details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_handlesNullTaskAndNullBreakKindSafely() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        PanacheMock.doReturn(List.of(createManhour(null, at(10, 0), at(10, 30), 30)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(null, at(11, 0), at(11, 15), 15)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, at(17, 0));

        assertEquals(2, details.size());
        assertEquals("", details.get(0).getTaskLabel());
        assertEquals("", details.get(1).getTaskLabel());
    }

    @Test
    void loadDailyWorkDetails_returnsEmptyListWhenUserOrTargetDateIsNull() {
        assertTrue(summaryService.loadDailyWorkDetails(null, TARGET_DATE, at(17, 0)).isEmpty());
        assertTrue(summaryService.loadDailyWorkDetails(user, null, at(17, 0)).isEmpty());
    }

    @Test
    void loadDailyWorkDetails_returnsNullDurationForFutureDayUnclosedRecords() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(10, 0), null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of(createBreak(BreakKind.BREAK, at(11, 0), null, 0)))
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        ZonedDateTime previousDay = TARGET_DATE.minusDays(1).atTime(23, 0).atZone(SYSTEM_ZONE);
        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, previousDay);

        assertEquals(2, details.size());
        assertNull(details.get(0).getDurationMins());
        assertNull(details.get(1).getDurationMins());
    }

    @Test
    void loadDailyWorkDetails_evaluatesIsTodayInSystemDefaultTimeZone() {
        PanacheMock.mock(TaskManhourFact.class);
        PanacheMock.mock(BreakFact.class);

        Task task = createTask(1L, "PRJ-A", "プロジェクトA");
        PanacheMock.doReturn(List.of(createManhour(task, at(0, 10), null, 0)))
            .when(TaskManhourFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));
        PanacheMock.doReturn(List.of())
            .when(BreakFact.class).findByTargetDate(eq(user), eq(TARGET_DATE));

        // 00:30 on TARGET_DATE in SYSTEM_ZONE, viewed from an offset where local date differs
        ZonedDateTime systemNow = TARGET_DATE.atTime(0, 30).atZone(SYSTEM_ZONE);
        ZoneOffset otherOffset = SYSTEM_ZONE.getRules().getOffset(systemNow.toInstant()).getTotalSeconds() >= 0
            ? ZoneOffset.ofHours(-12)
            : ZoneOffset.ofHours(14);
        ZonedDateTime nowInOtherZone = systemNow.withZoneSameInstant(otherOffset);

        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, TARGET_DATE, nowInOtherZone);

        assertEquals(1, details.size());
        assertEquals(20, details.get(0).getDurationMins());
    }

    @Test
    @TestTransaction
    void loadDailyWorkDetails_realDb_filtersByUserAndDateAndConvertsTimeZone() {
        WorkUser userA = new WorkUser();
        userA.userName = "daily-detail-user-a";
        userA.password = "pw";
        userA.role = "user";
        userA.persist();

        WorkUser userB = new WorkUser();
        userB.userName = "daily-detail-user-b";
        userB.password = "pw";
        userB.role = "user";
        userB.persist();

        Task taskA = new Task();
        taskA.user = userA;
        taskA.taskCode = "PRJ-A";
        taskA.taskName = "タスクA";
        taskA.availableFrom = LocalDate.of(2026, 1, 1);
        taskA.availableUntil = LocalDate.of(2026, 12, 31);
        taskA.persist();

        Task taskB = new Task();
        taskB.user = userB;
        taskB.taskCode = "PRJ-B";
        taskB.taskName = "他ユーザータスク";
        taskB.availableFrom = LocalDate.of(2026, 1, 1);
        taskB.availableUntil = LocalDate.of(2026, 12, 31);
        taskB.persist();

        ZonedDateTime startUtc = ZonedDateTime.of(2026, 12, 22, 1, 0, 0, 0, ZoneOffset.UTC);
        ZonedDateTime endUtc = ZonedDateTime.of(2026, 12, 22, 3, 0, 0, 0, ZoneOffset.UTC);
        ZonedDateTime breakStartUtc = ZonedDateTime.of(2026, 12, 22, 3, 0, 0, 0, ZoneOffset.UTC);
        ZonedDateTime breakEndUtc = ZonedDateTime.of(2026, 12, 22, 4, 0, 0, 0, ZoneOffset.UTC);

        TaskManhourFact userATarget = new TaskManhourFact();
        userATarget.task = taskA;
        userATarget.targetDate = TARGET_DATE;
        userATarget.workStartAt = startUtc;
        userATarget.workEndAt = endUtc;
        userATarget.persist();

        BreakFact userABreakTarget = new BreakFact();
        userABreakTarget.user = userA;
        userABreakTarget.targetDate = TARGET_DATE;
        userABreakTarget.breakKind = BreakKind.LUNCH;
        userABreakTarget.breakStartAt = breakStartUtc;
        userABreakTarget.breakEndAt = breakEndUtc;
        userABreakTarget.persist();

        // Noise: userA on another date
        TaskManhourFact userAOtherDate = new TaskManhourFact();
        userAOtherDate.task = taskA;
        userAOtherDate.targetDate = TARGET_DATE.minusDays(1);
        userAOtherDate.workStartAt = startUtc.minusDays(1);
        userAOtherDate.workEndAt = endUtc.minusDays(1);
        userAOtherDate.persist();

        BreakFact userABreakOtherDate = new BreakFact();
        userABreakOtherDate.user = userA;
        userABreakOtherDate.targetDate = TARGET_DATE.minusDays(1);
        userABreakOtherDate.breakKind = BreakKind.BREAK;
        userABreakOtherDate.breakStartAt = breakStartUtc.minusDays(1);
        userABreakOtherDate.breakEndAt = breakEndUtc.minusDays(1);
        userABreakOtherDate.persist();

        // Noise: userB on TARGET_DATE
        TaskManhourFact userBTarget = new TaskManhourFact();
        userBTarget.task = taskB;
        userBTarget.targetDate = TARGET_DATE;
        userBTarget.workStartAt = startUtc;
        userBTarget.workEndAt = endUtc;
        userBTarget.persist();

        BreakFact userBBreakTarget = new BreakFact();
        userBBreakTarget.user = userB;
        userBBreakTarget.targetDate = TARGET_DATE;
        userBBreakTarget.breakKind = BreakKind.PRIVATE_OUT;
        userBBreakTarget.breakStartAt = breakStartUtc;
        userBBreakTarget.breakEndAt = breakEndUtc;
        userBBreakTarget.persist();

        Long userAId = userA.id;
        entityManager.flush();
        entityManager.clear();

        WorkUser reloadedUserA = WorkUser.findById(userAId);
        List<DailyWorkDetail> details = injectedSummaryService.loadDailyWorkDetails(reloadedUserA, TARGET_DATE);

        assertEquals(2, details.size());

        assertEquals("PRJ-A: タスクA", details.get(0).getTaskLabel());
        assertEquals(SYSTEM_ZONE, details.get(0).getStartAt().getZone());
        assertEquals(startUtc.toInstant(), details.get(0).getStartAt().toInstant());
        assertEquals(SYSTEM_ZONE, details.get(0).getEndAt().getZone());
        assertEquals(endUtc.toInstant(), details.get(0).getEndAt().toInstant());
        assertEquals(120, details.get(0).getDurationMins());

        assertEquals("昼休み", details.get(1).getTaskLabel());
        assertEquals(SYSTEM_ZONE, details.get(1).getStartAt().getZone());
        assertEquals(breakStartUtc.toInstant(), details.get(1).getStartAt().toInstant());
        assertEquals(SYSTEM_ZONE, details.get(1).getEndAt().getZone());
        assertEquals(breakEndUtc.toInstant(), details.get(1).getEndAt().toInstant());
        assertEquals(60, details.get(1).getDurationMins());
    }
}
