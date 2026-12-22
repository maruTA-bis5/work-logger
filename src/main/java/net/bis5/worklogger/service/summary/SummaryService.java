package net.bis5.worklogger.service.summary;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;

import org.apache.commons.lang3.tuple.Pair;

import io.quarkus.runtime.annotations.RegisterForReflection;
import net.bis5.worklogger.entity.AttendanceFact;
import net.bis5.worklogger.entity.BreakFact;
import net.bis5.worklogger.entity.BreakKind;
import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.TaskManhourFact;
import net.bis5.worklogger.entity.WorkUser;

@ApplicationScoped
public class SummaryService {

    public Pair<SummaryTasks, List<SummaryDay>> loadSummarySumSameCodeWork(WorkUser user, YearMonth targetMonth) {
        return loadSummary(user, targetMonth, true);
    }

    public Pair<SummaryTasks, List<SummaryDay>> loadSummary(WorkUser user, YearMonth targetMonth) {
        return loadSummary(user, targetMonth, false);
    }

    private Pair<SummaryTasks, List<SummaryDay>> loadSummary(WorkUser user, YearMonth targetMonth, boolean sumSameCodeWork) {
        List<AttendanceFact> attendanceFacts = AttendanceFact.findByYearMonth(user, targetMonth);
        List<BreakFact> breakFacts = BreakFact.findByYearMonth(user, targetMonth);
        List<TaskManhourFact> manhourFacts = TaskManhourFact.findByYearMonth(user, targetMonth);
        return buildSummary(targetMonth, attendanceFacts, breakFacts, manhourFacts, sumSameCodeWork);
    }

    protected Pair<SummaryTasks, List<SummaryDay>> buildSummary(
            YearMonth targetMonth,
            List<AttendanceFact> attendanceFacts,
            List<BreakFact> breakFacts,
            List<TaskManhourFact> manhourFacts,
            boolean sumSameCodeWork) {
        Map<LocalDate, AttendanceFact> attendanceByDate = attendanceFacts.stream()
            .collect(Collectors.toMap(a -> a.targetDate, a -> a));
        Map<LocalDate, List<BreakFact>> breaksByDate = breakFacts.stream()
            .collect(Collectors.groupingBy(b -> b.targetDate, Collectors.toList()));
        Map<LocalDate, Map<Long/*taskId*/, List<TaskManhourFact>>> manhoursByTaskByDate = manhourFacts.stream()
            .collect(Collectors.groupingBy(m -> m.targetDate, Collectors.groupingBy(m -> m.task.id, Collectors.toList())));
        List<Task> tasks = manhoursByTaskByDate.values().stream()
            .map(Map::values)
            .flatMap(Collection::stream)
            .flatMap(List::stream)
            .map(t -> t.task)
            .distinct()
            .sorted(Comparator.comparing((Task t) -> t.taskCode).thenComparing(t -> t.id))
            .collect(Collectors.toList());

        Map</*taskId*/Long, /*taskCode*/String> taskCodeDic = tasks.stream().collect(Collectors.toMap(t -> t.id, t -> t.taskCode));
        Map</*taskCode*/String, Task> tasksToDisplay = new HashMap<>();
        if (sumSameCodeWork) {
            for (var task : tasks) {
                String code = task.taskCode;
                Task toDisplay = tasksToDisplay.computeIfAbsent(code, c -> {
                    var t = new Task();
                    t.id = task.id;
                    t.taskCode = c;
                    return t;
                });
                if (toDisplay.taskName == null) {
                    toDisplay.taskName = task.taskName;
                } else {
                    toDisplay.taskName += "," + task.taskName;
                }
            }
            tasks = new ArrayList<>(tasksToDisplay.values());
        }

        List<SummaryDay> days = new ArrayList<>();
        for (LocalDate d = targetMonth.atDay(1); YearMonth.from(d).equals(targetMonth); d = d.plusDays(1)) {
            Map</*taskId*/Long, List<TaskManhourFact>> manhours = manhoursByTaskByDate.getOrDefault(d, Collections.emptyMap());
            if (sumSameCodeWork) {
                Map</*taskCode*/String, List<TaskManhourFact>> manhoursByTaskCode
                    = manhours.entrySet().stream()
                        .map(e -> Pair.of(taskCodeDic.get(e.getKey()), e.getValue()))
                        .collect(Collectors.groupingBy(Pair::getKey, Collectors.flatMapping(e -> e.getValue().stream(), Collectors.toList())));
                manhours = manhoursByTaskCode.entrySet().stream()
                    .collect(Collectors.toMap(e -> tasksToDisplay.get(e.getKey()).id, Map.Entry::getValue));
            }
            days.add(new SummaryDay(d, attendanceByDate.get(d), breaksByDate.getOrDefault(d, Collections.emptyList()), manhours));
        }

        var summaryTasks = new SummaryTasks(tasks);
        days.sort(Comparator.comparing(SummaryDay::getTargetDate));
        return Pair.of(summaryTasks, days);
    }

    public List<DailyWorkDetail> loadDailyWorkDetails(WorkUser user, LocalDate targetDate) {
        return loadDailyWorkDetails(user, targetDate, ZonedDateTime.now(ZoneId.systemDefault()));
    }

    List<DailyWorkDetail> loadDailyWorkDetails(WorkUser user, LocalDate targetDate, ZonedDateTime now) {
        if (user == null || targetDate == null) {
            return List.of();
        }
        LocalDate today = now != null ? now.withZoneSameInstant(ZoneId.systemDefault()).toLocalDate() : null;
        boolean isToday = targetDate != null && targetDate.equals(today);
        List<DailyWorkDetail> details = new ArrayList<>();
        for (TaskManhourFact manhour : TaskManhourFact.findByTargetDate(user, targetDate)) {
            details.add(DailyWorkDetail.fromTaskManhour(manhour, now, isToday));
        }
        for (BreakFact breakFact : BreakFact.findByTargetDate(user, targetDate)) {
            details.add(DailyWorkDetail.fromBreak(breakFact, now, isToday));
        }
        details.sort(Comparator.comparing(DailyWorkDetail::getStartAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(DailyWorkDetail::getEndAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(DailyWorkDetail::getTaskLabel, Comparator.nullsLast(Comparator.naturalOrder())));
        return details;
    }

    @RegisterForReflection
    public static class DailyWorkDetail implements Serializable {
        private static final long serialVersionUID = 1L;

        private final ZonedDateTime startAt;
        private final ZonedDateTime endAt;
        private final String taskLabel;
        private final Integer durationMins;

        DailyWorkDetail(ZonedDateTime startAt, ZonedDateTime endAt, String taskLabel, Integer durationMins) {
            this.startAt = toSystemDefaultZone(startAt);
            this.endAt = toSystemDefaultZone(endAt);
            this.taskLabel = taskLabel;
            this.durationMins = durationMins;
        }

        static DailyWorkDetail fromTaskManhour(TaskManhourFact fact, ZonedDateTime now, boolean isToday) {
            Integer mins;
            if (fact.workEndAt != null) {
                mins = Math.max(0, fact.totalMins);
            } else {
                mins = isToday ? calcElapsedMins(fact.workStartAt, now) : null;
            }
            String label = fact.task != null
                ? Objects.toString(fact.task.taskCode, "") + ": " + Objects.toString(fact.task.taskName, "")
                : "";
            return new DailyWorkDetail(fact.workStartAt, fact.workEndAt, label, mins);
        }

        static DailyWorkDetail fromBreak(BreakFact fact, ZonedDateTime now, boolean isToday) {
            Integer mins;
            if (fact.breakEndAt != null) {
                mins = Math.max(0, fact.totalMins);
            } else {
                mins = isToday ? calcElapsedMins(fact.breakStartAt, now) : null;
            }
            String label = fact.breakKind != null ? fact.breakKind.getDisplayName() : "";
            return new DailyWorkDetail(fact.breakStartAt, fact.breakEndAt, label, mins);
        }

        private static ZonedDateTime toSystemDefaultZone(ZonedDateTime dateTime) {
            return dateTime != null ? dateTime.withZoneSameInstant(ZoneId.systemDefault()) : null;
        }

        private static int calcElapsedMins(ZonedDateTime startAt, ZonedDateTime now) {
            if (startAt == null || now == null) {
                return 0;
            }
            long secs = Math.max(0L, Duration.between(startAt, now).getSeconds());
            return (int) (secs / 60);
        }

        public ZonedDateTime getStartAt() {
            return startAt;
        }

        public ZonedDateTime getEndAt() {
            return endAt;
        }

        public String getTaskLabel() {
            return taskLabel;
        }

        public Integer getDurationMins() {
            return durationMins;
        }
    }

    public static class SummaryTasks implements Serializable {
        private static final long serialVersionUID = 1L;

        private final Map</*taskId*/Long, Task> taskById;

        SummaryTasks(List<Task> tasks) {
            this.taskById = tasks.stream()
                .collect(Collectors.toMap(t -> t.id, t -> t));
        }

        public List<Task> getTasksOrderByTaskCode() {
            return taskById.values().stream()
                .sorted(Comparator.comparing((Task t) -> t.taskCode).thenComparing(t -> t.id))
                .collect(Collectors.toList());
        }
    }

    @RegisterForReflection
    public static class SummaryDay implements Serializable {
        private static final long serialVersionUID = 1L;

        private final LocalDate targetDate;
        private final AttendanceFact attendance;
        private final List<BreakFact> breaks;
        private final Map</*taskId*/Long, List<TaskManhourFact>> manhours;
        SummaryDay(LocalDate targetDate, AttendanceFact attendance, List<BreakFact> breaks, Map<Long, List<TaskManhourFact>> manhours) {
            this.targetDate = targetDate;
            this.attendance = Objects.requireNonNullElseGet(attendance, AttendanceFact::new);
            this.breaks = breaks;
            this.manhours = manhours;
        }

        public LocalDate getTargetDate() {
            return targetDate;
        }

        public ZonedDateTime getWorkStartAt() {
            return attendance.workStartAt != null
                ? attendance.workStartAt.withZoneSameInstant(ZoneId.systemDefault())
                : null;
        }

        public ZonedDateTime getWorkEndAt() {
            return attendance.workEndAt != null
                ? attendance.workEndAt.withZoneSameInstant(ZoneId.systemDefault())
                : null;
        }

        public int getBreakMins() {
            return getBreakMins(BreakKind.BREAK);
        }

        public int getLunchMins() {
            return getBreakMins(BreakKind.LUNCH);
        }

        public int getPrivateOutMins() {
            return getBreakMins(BreakKind.PRIVATE_OUT);
        }

        private int getBreakMins(BreakKind kind) {
            return breaks.stream()
                .filter(b -> b.breakKind == kind)
                .mapToInt(b -> b.totalMins)
                .sum();
        }

        public int getTotalWorkMins() {
            return attendance.totalMins - getBreakMins() - getLunchMins() - getPrivateOutMins();
        }

        public int getManhourMinsByTaskId(long taskId) {
            return manhours.getOrDefault(taskId, Collections.emptyList())
                .stream()
                .mapToInt(m -> m.totalMins)
                .sum();
        }

        public Collection<TaskManhourFact> getManhours() {
            return manhours.values().stream().flatMap(List::stream).collect(Collectors.toList());
        }
    }
}
