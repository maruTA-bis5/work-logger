package net.bis5.worklogger.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.panache.mock.PanacheMock;
import io.quarkus.test.junit.QuarkusTest;
import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.TaskManhourFact;
import net.bis5.worklogger.entity.WorkUser;
import net.bis5.worklogger.service.summary.SummaryService;
import net.bis5.worklogger.service.summary.SummaryService.DailyWorkDetail;
import net.bis5.worklogger.service.summary.SummaryService.SummaryDay;
import net.bis5.worklogger.service.summary.SummaryService.SummaryTasks;

@QuarkusTest
class MonthlyReportViewTest {

    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        PanacheMock.mock(WorkUser.class);
        PanacheMock.doReturn(Optional.of(new WorkUser())).when(WorkUser.class).findByUserName(any());
        request = mock(HttpServletRequest.class);
        when(request.getRemoteUser()).thenReturn("user");
    }

    @AfterEach
    void tearDown() {
        PanacheMock.reset();
    }

    private static Task task(long id, String code, String name) {
        var t = new Task();
        t.id = id;
        t.taskCode = code;
        t.taskName = name;
        return t;
    }

    private static TaskManhourFact fact(Task task, LocalDate date, int mins) {
        var f = new TaskManhourFact();
        f.task = task;
        f.targetDate = date;
        f.totalMins = mins;
        return f;
    }

    private static SummaryService stubSummaryService(List<TaskManhourFact> facts) {
        return new SummaryService() {
            @Override
            public Pair<SummaryTasks, List<SummaryDay>> loadSummarySumSameCodeWork(WorkUser user, YearMonth targetMonth) {
                return buildSummary(targetMonth, List.of(), List.of(), facts, true);
            }

            @Override
            public Pair<SummaryTasks, List<SummaryDay>> loadSummary(WorkUser user, YearMonth targetMonth) {
                return buildSummary(targetMonth, List.of(), List.of(), facts, false);
            }
        };
    }

    @Test
    void refresh_sumSameCodeWork_computesExactMonthlyTotalsWithoutDroppingOrDoubleCounting() {
        YearMonth month = YearMonth.of(2021, 5);
        Task task1 = task(1L, "CODE-A", "Task A1");
        Task task2 = task(2L, "CODE-A", "Task A2");
        Task task3 = task(3L, "CODE-B", "Task B1");

        List<TaskManhourFact> facts = List.of(
            fact(task1, LocalDate.of(2021, 5, 1), 60),
            fact(task2, LocalDate.of(2021, 5, 1), 30),
            fact(task2, LocalDate.of(2021, 5, 2), 45),
            fact(task1, LocalDate.of(2021, 5, 3), 15),
            fact(task3, LocalDate.of(2021, 5, 3), 20)
        );

        var view = new MonthlyReportView(request, stubSummaryService(facts));
        view.initialize();
        view.setTargetMonth(month);
        view.setSumSameCodeWork(true);
        view.refresh();

        List<Task> tasks = view.getTasks();
        assertEquals(2, tasks.size());
        // Total for CODE-A: 60 + 30 + 45 + 15 = 150
        assertEquals(150, view.getManhourMins(tasks.get(0).id));
        // Total for CODE-B: 20
        assertEquals(20, view.getManhourMins(tasks.get(1).id));
    }

    @Test
    void refresh_separateTasks_computesExactMonthlyTotalsPerTask() {
        YearMonth month = YearMonth.of(2021, 5);
        Task task1 = task(1L, "CODE-A", "Task A1");
        Task task2 = task(2L, "CODE-A", "Task A2");

        List<TaskManhourFact> facts = List.of(
            fact(task1, LocalDate.of(2021, 5, 1), 60),
            fact(task2, LocalDate.of(2021, 5, 1), 30),
            fact(task2, LocalDate.of(2021, 5, 2), 45)
        );

        var view = new MonthlyReportView(request, stubSummaryService(facts));
        view.initialize();
        view.setTargetMonth(month);
        view.setSumSameCodeWork(false);
        view.refresh();

        List<Task> tasks = view.getTasks();
        assertEquals(2, tasks.size());
        assertEquals(60, view.getManhourMins(1L));
        assertEquals(75, view.getManhourMins(2L));
    }

    @Test
    void selectDay_loadsDetailsAndStoresSelectedDate() {
        var user = new WorkUser();
        user.id = 1L;
        PanacheMock.doReturn(Optional.of(user)).when(WorkUser.class).findByUserName("user");

        SummaryService summaryService = mock(SummaryService.class);
        LocalDate targetDate = LocalDate.of(2026, 12, 22);
        DailyWorkDetail detail = mock(DailyWorkDetail.class);
        List<DailyWorkDetail> expected = List.of(detail);
        when(summaryService.loadDailyWorkDetails(user, targetDate)).thenReturn(expected);

        var view = new MonthlyReportView(request, summaryService);
        view.initialize();
        view.selectDay(targetDate);

        assertEquals(targetDate, view.getSelectedDate());
        assertSame(expected, view.getDailyDetails());
        verify(summaryService).loadDailyWorkDetails(user, targetDate);
    }

    @Test
    void selectDay_keepsPreviousSelectionWhenLoadFails() {
        var user = new WorkUser();
        user.id = 1L;
        PanacheMock.doReturn(Optional.of(user)).when(WorkUser.class).findByUserName("user");

        SummaryService summaryService = mock(SummaryService.class);
        LocalDate initialDate = LocalDate.of(2026, 12, 21);
        LocalDate failingDate = LocalDate.of(2026, 12, 22);
        List<DailyWorkDetail> initialDetails = List.of(mock(DailyWorkDetail.class));
        when(summaryService.loadDailyWorkDetails(user, initialDate)).thenReturn(initialDetails);
        when(summaryService.loadDailyWorkDetails(user, failingDate)).thenThrow(new RuntimeException("db error"));

        var view = new MonthlyReportView(request, summaryService);
        view.initialize();
        view.selectDay(initialDate);

        assertThrows(RuntimeException.class, () -> view.selectDay(failingDate));
        assertEquals(initialDate, view.getSelectedDate());
        assertSame(initialDetails, view.getDailyDetails());
    }

    @Test
    void refresh_resetsSelectedDateAndDailyDetails() {
        var user = new WorkUser();
        user.id = 1L;
        PanacheMock.doReturn(Optional.of(user)).when(WorkUser.class).findByUserName("user");

        SummaryService summaryService = mock(SummaryService.class);
        LocalDate targetDate = LocalDate.of(2026, 12, 22);
        DailyWorkDetail detail = mock(DailyWorkDetail.class);
        when(summaryService.loadDailyWorkDetails(user, targetDate)).thenReturn(List.of(detail));
        when(summaryService.loadSummary(any(WorkUser.class), any(YearMonth.class)))
            .thenReturn(Pair.of(mock(SummaryTasks.class), List.of()));

        var view = new MonthlyReportView(request, summaryService);
        view.initialize();
        view.selectDay(targetDate);
        view.refresh();

        assertNull(view.getSelectedDate());
        assertTrue(view.getDailyDetails().isEmpty());
    }

    @Test
    void toZeroPaddedHHMM_delegatesToFormatAndHandlesNull() {
        var view = new MonthlyReportView(request, stubSummaryService(List.of()));
        view.initialize();

        assertNull(view.toZeroPaddedHHMM(null));
        assertEquals("00:30", view.toZeroPaddedHHMM(30));
        assertEquals("02:00", view.toZeroPaddedHHMM(120));
    }

    @Test
    void getManhourMins_returnsZeroBeforeRefresh() {
        var view = new MonthlyReportView(request, stubSummaryService(List.of()));
        view.initialize();

        assertEquals(0, view.getManhourMins(1L));
    }
}
