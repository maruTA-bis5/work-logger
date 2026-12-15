package net.bis5.worklogger.service.summary;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;

import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.TaskManhourFact;
import net.bis5.worklogger.service.summary.SummaryService.SummaryDay;
import net.bis5.worklogger.service.summary.SummaryService.SummaryTasks;

class SummaryServiceTest {

    private final SummaryService summaryService = new SummaryService();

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
    void sumSameCodeWork_sameCodeDifferentTasksAcrossAndOnSameDays_notDroppedOrDuplicated() {
        YearMonth month = YearMonth.of(2021, 5);
        Task task1 = task(1L, "CODE-A", "Task A1");
        Task task2 = task(2L, "CODE-A", "Task A2");
        Task task3 = task(3L, "CODE-B", "Task B1");

        List<TaskManhourFact> facts = List.of(
            // Day 1: both Task 1 and Task 2 (same day, same code, different tasks)
            fact(task1, LocalDate.of(2021, 5, 1), 60),
            fact(task2, LocalDate.of(2021, 5, 1), 30),
            // Day 2: only Task 2 (non-representative task on its own day)
            fact(task2, LocalDate.of(2021, 5, 2), 45),
            // Day 3: only Task 1 + Task 3
            fact(task1, LocalDate.of(2021, 5, 3), 15),
            fact(task3, LocalDate.of(2021, 5, 3), 20)
        );

        Pair<SummaryTasks, List<SummaryDay>> result = summaryService.buildSummary(
            month, List.of(), List.of(), facts, true);

        List<Task> tasks = result.getLeft().getTasksOrderByTaskCode();
        assertEquals(2, tasks.size());
        Task mergedCodeA = tasks.get(0);
        Task codeB = tasks.get(1);
        assertEquals("CODE-A", mergedCodeA.taskCode);
        assertEquals("Task A1,Task A2", mergedCodeA.taskName);
        assertEquals("CODE-B", codeB.taskCode);
        assertEquals("Task B1", codeB.taskName);

        List<SummaryDay> days = result.getRight();
        SummaryDay day1 = days.get(0);
        SummaryDay day2 = days.get(1);
        SummaryDay day3 = days.get(2);
        SummaryDay day4 = days.get(3);

        // Day 1: 60 + 30 = 90 mins, and no duplicate facts in getManhours()
        assertEquals(90, day1.getManhourMinsByTaskId(mergedCodeA.id));
        assertEquals(0, day1.getManhourMinsByTaskId(codeB.id));
        assertEquals(2, day1.getManhours().size());

        // Day 2: Task 2's 45 mins must NOT be dropped
        assertEquals(45, day2.getManhourMinsByTaskId(mergedCodeA.id));
        assertEquals(0, day2.getManhourMinsByTaskId(codeB.id));
        assertEquals(1, day2.getManhours().size());

        // Day 3: Task 1 (15) and Task 3 (20)
        assertEquals(15, day3.getManhourMinsByTaskId(mergedCodeA.id));
        assertEquals(20, day3.getManhourMinsByTaskId(codeB.id));

        // Day 4: no work
        assertEquals(0, day4.getManhourMinsByTaskId(mergedCodeA.id));
        assertEquals(0, day4.getManhourMinsByTaskId(codeB.id));
    }

    @Test
    void separateTasks_sameCodeDifferentTasks_keptDistinct() {
        YearMonth month = YearMonth.of(2021, 5);
        Task task1 = task(1L, "CODE-A", "Task A1");
        Task task2 = task(2L, "CODE-A", "Task A2");

        List<TaskManhourFact> facts = List.of(
            fact(task1, LocalDate.of(2021, 5, 1), 60),
            fact(task2, LocalDate.of(2021, 5, 1), 30),
            fact(task2, LocalDate.of(2021, 5, 2), 45)
        );

        Pair<SummaryTasks, List<SummaryDay>> result = summaryService.buildSummary(
            month, List.of(), List.of(), facts, false);

        List<Task> tasks = result.getLeft().getTasksOrderByTaskCode();
        assertEquals(2, tasks.size());
        assertEquals(1L, tasks.get(0).id);
        assertEquals(2L, tasks.get(1).id);

        SummaryDay day1 = result.getRight().get(0);
        SummaryDay day2 = result.getRight().get(1);
        assertEquals(60, day1.getManhourMinsByTaskId(1L));
        assertEquals(30, day1.getManhourMinsByTaskId(2L));
        assertEquals(0, day2.getManhourMinsByTaskId(1L));
        assertEquals(45, day2.getManhourMinsByTaskId(2L));
    }

    @Test
    void largeTaskIds_deduplicatedCorrectly() {
        YearMonth month = YearMonth.of(2021, 5);
        // Two distinct Task instances with the same Long id >= 128
        Task task1a = task(200L, "CODE-A", "Task A");
        Task task1b = task(200L, "CODE-A", "Task A");

        List<TaskManhourFact> facts = List.of(
            fact(task1a, LocalDate.of(2021, 5, 1), 30),
            fact(task1b, LocalDate.of(2021, 5, 2), 40)
        );

        Pair<SummaryTasks, List<SummaryDay>> result = summaryService.buildSummary(
            month, List.of(), List.of(), facts, true);

        List<Task> tasks = result.getLeft().getTasksOrderByTaskCode();
        assertEquals(1, tasks.size());
        assertEquals(200L, tasks.get(0).id);
        assertEquals(30, result.getRight().get(0).getManhourMinsByTaskId(200L));
        assertEquals(40, result.getRight().get(1).getManhourMinsByTaskId(200L));
    }
}
