package net.bis5.worklogger.entity;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import io.quarkus.panache.common.Parameters;

@Entity
@Table(name = "break_fact")
public class BreakFact extends PanacheEntityBase implements Serializable {
    
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    public WorkUser user;
    @Column(name = "target_date")
    public LocalDate targetDate;
    @Enumerated(EnumType.STRING)
    @Column(name = "break_kind")
    public BreakKind breakKind;
    @Column(name = "break_start_at")
    public ZonedDateTime breakStartAt;
    @Column(name = "break_end_at")
    public ZonedDateTime breakEndAt;
    @Column(name = "total_mins")
    public int totalMins;
    @Version
    public Long version;

    @Override
    public void persist() {
        preSave();
        super.persist();
    }

    private void preSave() {
        if (breakStartAt == null || breakEndAt == null) {
            totalMins = 0;
        } else {
            Duration breakDuration = Duration.between(breakStartAt, breakEndAt);
            var totalSecs = breakDuration.getSeconds();
            totalMins = (int)totalSecs/60;
        }
    }

    public void merge() {
        preSave();
        getEntityManager().merge(this);
    }

    public static Optional<BreakFact> findInProgressBreak(WorkUser user, LocalDate targetDate, BreakKind kind) {
        return Optional.ofNullable(
            find("user = :user and targetDate = :targetDate and breakKind = :kind and breakEndAt is null",
                Parameters.with("user", user).and("targetDate", targetDate).and("kind", kind)).firstResult()
        );
    }

    public static List<BreakFact> findByTargetDate(WorkUser user, LocalDate targetDate) {
        return find("user = :user AND targetDate = :targetDate",
            Parameters.with("user", user).and("targetDate", targetDate))
            .list();
    }

    public static List<BreakFact> findByYearMonth(WorkUser user, YearMonth targetMonth) {
        return find("user = :user AND targetDate BETWEEN :from AND :to", 
            Parameters.with("user", user)
                .and("from", targetMonth.atDay(1))
                .and("to", targetMonth.atEndOfMonth())
            ).list();
    }

}
