package com.team.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.MemberTaskStats;
import com.team.dashboard.dto.TaskCounts;
import com.team.dashboard.dto.TaskInfo;

/* Les règles de calcul, cas limites compris. "Aujourd'hui" est fixé au 11/12/2026. */
class TaskStatisticsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private static TaskInfo task(String status, Long assignee, String dueDate) {
        return new TaskInfo(1L, "Tâche", status, assignee, dueDate, 10L);
    }

    @Test
    void noTaskMeansZeroPercentAndNoDivisionByZero() {
        TaskCounts counts = TaskStatistics.count(List.of(), TODAY);
        assertThat(counts.total()).isZero();
        assertThat(counts.progressPercent()).isZero();
        assertThat(counts.overdue()).isZero();
        assertThat(TaskStatistics.progressPercent(0, 0)).isZero();
    }

    @Test
    void statusesAreMappedToDashboardCategories() {
        assertThat(TaskStatistics.categoryOf("TO_DO")).isEqualTo(TaskStatistics.NOT_STARTED);
        assertThat(TaskStatistics.categoryOf("IN_PROGRESS")).isEqualTo(TaskStatistics.IN_PROGRESS);
        assertThat(TaskStatistics.categoryOf("IN_REVIEW")).isEqualTo(TaskStatistics.IN_PROGRESS);
        assertThat(TaskStatistics.categoryOf("DONE")).isEqualTo(TaskStatistics.DONE);
        assertThat(TaskStatistics.categoryOf(" in_review ")).isEqualTo(TaskStatistics.IN_PROGRESS);
    }

    @Test
    void progressIsDoneOverTotalRounded() {
        assertThat(TaskStatistics.progressPercent(1, 3)).isEqualTo(33);
        assertThat(TaskStatistics.progressPercent(2, 3)).isEqualTo(67);
        assertThat(TaskStatistics.progressPercent(4, 4)).isEqualTo(100);
    }

    @Test
    void overdueMeansDueBeforeTodayAndNotDone() {
        assertThat(TaskStatistics.isOverdue(task("TO_DO", null, "2026-12-10"), TODAY)).isTrue();
        assertThat(TaskStatistics.isOverdue(task("IN_REVIEW", null, "2026-01-01"), TODAY)).isTrue();
        assertThat(TaskStatistics.isOverdue(task("TO_DO", null, "2026-12-11"), TODAY)).as("échéance aujourd'hui").isFalse();
        assertThat(TaskStatistics.isOverdue(task("DONE", null, "2026-12-01"), TODAY)).as("terminée").isFalse();
        assertThat(TaskStatistics.isOverdue(task("TO_DO", null, null), TODAY)).as("sans échéance").isFalse();
        assertThat(TaskStatistics.isOverdue(task("TO_DO", null, "pas une date"), TODAY)).as("date illisible").isFalse();
    }

    @Test
    void unknownStatusIsCountedInTotalAndReportedWithoutCrash() {
        List<TaskInfo> tasks = List.of(task("DONE", 1L, null), task("BLOCKED", 1L, "2026-12-01"), task(null, null, null));

        TaskCounts counts = TaskStatistics.count(tasks, TODAY);

        assertThat(counts.total()).isEqualTo(3);
        assertThat(counts.done()).isEqualTo(1);
        assertThat(counts.unknown()).isEqualTo(2);
        assertThat(counts.unknownStatuses()).containsExactly("(aucun)", "BLOCKED");
        assertThat(counts.byStatus()).containsEntry("BLOCKED", 1L).containsEntry("TO_DO", 0L);
        assertThat(counts.overdue()).as("une tâche BLOCKED en retard reste en retard").isEqualTo(1);
        assertThat(counts.progressPercent()).isEqualTo(33);
    }

    @Test
    void fullExampleCountsEveryCategory() {
        List<TaskInfo> tasks = List.of(
                task("DONE", 1L, "2026-12-01"),
                task("TO_DO", 1L, "2026-12-10"),
                task("IN_REVIEW", 2L, "2026-12-11"),
                task("IN_PROGRESS", null, null));

        TaskCounts counts = TaskStatistics.count(tasks, TODAY);

        assertThat(counts.done()).isEqualTo(1);
        assertThat(counts.inProgress()).isEqualTo(2);
        assertThat(counts.notStarted()).isEqualTo(1);
        assertThat(counts.overdue()).isEqualTo(1);
        assertThat(counts.progressPercent()).isEqualTo(25);
    }

    @Test
    void perMemberListsEveryMemberThenFormerMembersThenUnassigned() {
        List<TaskInfo> tasks = List.of(task("DONE", 1L, null), task("TO_DO", 1L, null),
                task("TO_DO", 7L, null), task("IN_PROGRESS", null, null));
        List<MemberInfo> members = List.of(new MemberInfo(1L, "a@test.ma", "ADMIN"), new MemberInfo(2L, null, "USER"));

        List<MemberTaskStats> rows = TaskStatistics.perMember(tasks, members, TODAY);

        assertThat(rows).extracting(MemberTaskStats::userId).containsExactly(1L, 2L, 7L, null);
        assertThat(rows.get(0).progressPercent()).isEqualTo(50);
        assertThat(rows.get(1).total()).as("membre sans tâche").isZero();
        assertThat(rows.get(1).label()).isEqualTo("Utilisateur #2");
        assertThat(rows.get(3).label()).isEqualTo("Non assignées");
    }

    @Test
    void demoTasksAreAlwaysTheSame() {
        assertThat(DemoTasks.forProject(3L, List.of(1L, 2L), TODAY))
                .isEqualTo(DemoTasks.forProject(3L, List.of(1L, 2L), TODAY))
                .isNotEmpty();
    }
}
