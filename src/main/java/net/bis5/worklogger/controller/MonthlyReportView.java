package net.bis5.worklogger.controller;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.tuple.Pair;

import net.bis5.worklogger.entity.Task;
import net.bis5.worklogger.entity.WorkUser;
import net.bis5.worklogger.service.summary.SummaryService;
import net.bis5.worklogger.service.summary.SummaryService.DailyWorkDetail;
import net.bis5.worklogger.service.summary.SummaryService.SummaryDay;
import net.bis5.worklogger.service.summary.SummaryService.SummaryTasks;
import net.bis5.worklogger.utils.Format;

@Named
@ViewScoped
public class MonthlyReportView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final HttpServletRequest request;
    private WorkUser user;

    private final SummaryService summaryService;

    @Inject
    public MonthlyReportView(HttpServletRequest request, SummaryService summaryService) {
        this.request = request;
        this.summaryService = summaryService;
    }

    @PostConstruct
    void initialize() {
        user = WorkUser.findByUserName(request.getRemoteUser()).get();
    }

    private YearMonth targetMonth = YearMonth.now();

    public void setTargetMonth(YearMonth targetMonth) {
        this.targetMonth = targetMonth;
    }

    public YearMonth getTargetMonth() {
        return targetMonth;
    }

    private boolean sumSameCodeWork;

    public void setSumSameCodeWork(boolean sumSameCodeWork) {
        this.sumSameCodeWork = sumSameCodeWork;
    }

    public boolean isSumSameCodeWork() {
        return sumSameCodeWork;
    }

    public void refresh() {
        Pair<SummaryTasks, List<SummaryDay>> summary;
        if (isSumSameCodeWork()) {
            summary = summaryService.loadSummarySumSameCodeWork(user, targetMonth);
        } else {
            summary = summaryService.loadSummary(user, targetMonth);
        }
        manhourMinsByTask = summary.getLeft().getTasksOrderByTaskCode().stream()
            .collect(Collectors.toMap(
                t -> t.id,
                t -> summary.getRight().stream()
                    .mapToInt(d -> d.getManhourMinsByTaskId(t.id))
                    .sum()
            ));
        tasks = summary.getLeft();
        rows = summary.getRight();
        selectedDate = null;
        dailyDetails = List.of();
    }

    private List<SummaryDay> rows;
    private SummaryTasks tasks;
    private Map<Long/*taskId*/, Integer/*mins*/> manhourMinsByTask;

    private LocalDate selectedDate;
    private List<DailyWorkDetail> dailyDetails = List.of();

    public List<SummaryDay> getRows() {
        return rows;
    }

    public List<Task> getTasks() {
        return tasks == null ? List.of() : tasks.getTasksOrderByTaskCode();
    }

    public int getManhourMins(Long taskId) {
        return manhourMinsByTask == null ? 0 : manhourMinsByTask.getOrDefault(taskId, 0);
    }

    public LocalDate getSelectedDate() {
        return selectedDate;
    }

    public List<DailyWorkDetail> getDailyDetails() {
        return dailyDetails;
    }

    public void selectDay(LocalDate targetDate) {
        List<DailyWorkDetail> details = summaryService.loadDailyWorkDetails(user, targetDate);
        this.selectedDate = targetDate;
        this.dailyDetails = details;
    }

    public String toHHMM(int mins) {
        return Format.toHHMM(mins);
    }

    public String toZeroPaddedHHMM(Integer mins) {
        return mins == null ? null : Format.toZeroPaddedHHMM(mins);
    }
}
