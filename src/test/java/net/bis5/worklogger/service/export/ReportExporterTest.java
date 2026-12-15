package net.bis5.worklogger.service.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.tuple.Pair;
import org.bbreak.excella.reports.model.ReportBook;
import org.bbreak.excella.reports.model.ReportSheet;
import org.bbreak.excella.reports.tag.SingleParamParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkus.panache.mock.PanacheMock;
import io.quarkus.test.junit.QuarkusTest;
import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.TaskManhourFact;
import net.bis5.worklogger.entity.WorkUser;
import net.bis5.worklogger.service.summary.SummaryService;
import net.bis5.worklogger.service.summary.SummaryService.SummaryDay;
import net.bis5.worklogger.service.summary.SummaryService.SummaryTasks;

@QuarkusTest
class ReportExporterTest {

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

    @Test
    void createReportBook_sameCodeDifferentTasks_exportsAllDaysWithoutDropping() {
        YearMonth month = YearMonth.of(2021, 5);
        Task task1 = task(1L, "CODE-A", "Task A1");
        Task task2 = task(2L, "CODE-A", "Task A2");

        List<TaskManhourFact> facts = List.of(
            fact(task1, LocalDate.of(2021, 5, 1), 60),
            fact(task2, LocalDate.of(2021, 5, 1), 30),
            fact(task2, LocalDate.of(2021, 5, 2), 45)
        );

        SummaryService stubSummaryService = new SummaryService() {
            @Override
            public Pair<SummaryTasks, List<SummaryDay>> loadSummarySumSameCodeWork(WorkUser user, YearMonth targetMonth) {
                return buildSummary(targetMonth, List.of(), List.of(), facts, true);
            }
        };

        var parameter = new ReportExportParameter();
        parameter.setTargetMonth(month);
        parameter.setTemplateSheetName("Sheet1");
        parameter.setDateTag("date__N__");
        parameter.setWorkStartTimeTag("workStartTime__N__");
        parameter.setWorkEndTimeTag("workEndTime__N__");
        parameter.setRestTimeTag("restTime__N__");
        parameter.setTaskCodeTag("taskCode__N__");
        parameter.setTaskNameTag("taskName__N__");
        parameter.setTaskWorkTimeTag("task__M__WorkTime__N__");

        var exporter = new ReportExporter(request, stubSummaryService);
        ReportBook book = exporter.createReportBook(parameter);
        ReportSheet sheet = book.getReportSheets().get(0);

        assertEquals("CODE-A", sheet.getParam(SingleParamParser.DEFAULT_TAG, "taskCode1"));
        assertEquals("Task A1,Task A2", sheet.getParam(SingleParamParser.DEFAULT_TAG, "taskName1"));
        // Day 1: 90 mins = 1.50 hours
        assertEquals(new BigDecimal("1.50"), sheet.getParam(SingleParamParser.DEFAULT_TAG, "task1WorkTime1"));
        // Day 2: 45 mins = 0.75 hours (must not be dropped!)
        assertEquals(new BigDecimal("0.75"), sheet.getParam(SingleParamParser.DEFAULT_TAG, "task1WorkTime2"));
        // Day 3: 0 mins = 0.00 hours
        assertEquals(new BigDecimal("0.00"), sheet.getParam(SingleParamParser.DEFAULT_TAG, "task1WorkTime3"));
    }
}
