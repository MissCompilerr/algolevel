package com.algolevel.admin.service;

import com.algolevel.admin.dto.AdminAnalyticsDtos.AdminAnalyticsDashboardResponse;
import com.algolevel.admin.dto.AdminAnalyticsDtos.DebugUsageRow;
import com.algolevel.admin.dto.AdminAnalyticsDtos.DropoffRow;
import com.algolevel.admin.dto.AdminAnalyticsDtos.FunnelRow;
import com.algolevel.admin.dto.AdminAnalyticsDtos.PracticeSummaryRow;
import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyComparisonStats;
import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyParticipantRow;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAnalyticsService {

    private final JdbcTemplate jdbcTemplate;
    private final StudyStatisticsService statisticsService;

    public AdminAnalyticsService(
            JdbcTemplate jdbcTemplate, StudyStatisticsService statisticsService) {
        this.jdbcTemplate = jdbcTemplate;
        this.statisticsService = statisticsService;
    }

    @Transactional(readOnly = true)
    public AdminAnalyticsDashboardResponse getDashboard() {
        List<FunnelRow> funnel =
                jdbcTemplate.query(
                        "SELECT algorithm, viz_opened_users, viz_completed_users,"
                            + " quiz_started_users, quiz_passed_users, level_completed_users FROM"
                            + " v_analytics_funnel ORDER BY algorithm",
                        (rs, rowNum) ->
                                new FunnelRow(
                                        rs.getString("algorithm"),
                                        rs.getLong("viz_opened_users"),
                                        rs.getLong("viz_completed_users"),
                                        rs.getLong("quiz_started_users"),
                                        rs.getLong("quiz_passed_users"),
                                        rs.getLong("level_completed_users")));

        List<DebugUsageRow> debugUsage =
                jdbcTemplate.query(
                        "SELECT algorithm, debug_runs, debug_errors, divergence_shown FROM"
                                + " v_analytics_debug_usage ORDER BY algorithm",
                        (rs, rowNum) ->
                                new DebugUsageRow(
                                        rs.getString("algorithm"),
                                        rs.getLong("debug_runs"),
                                        rs.getLong("debug_errors"),
                                        rs.getLong("divergence_shown")));

        List<PracticeSummaryRow> practice =
                jdbcTemplate.query(
                        "SELECT algorithm, problems_opened, sample_runs, submissions,"
                            + " self_verified_solves, server_verified_solves, hints_unlocked FROM"
                            + " v_analytics_practice_summary ORDER BY algorithm",
                        (rs, rowNum) ->
                                new PracticeSummaryRow(
                                        rs.getString("algorithm"),
                                        rs.getLong("problems_opened"),
                                        rs.getLong("sample_runs"),
                                        rs.getLong("submissions"),
                                        rs.getLong("self_verified_solves"),
                                        rs.getLong("server_verified_solves"),
                                        rs.getLong("hints_unlocked")));

        List<DropoffRow> dropoff =
                jdbcTemplate.query(
                        "SELECT last_event_name, sessions_ended FROM v_analytics_dropoff ORDER BY"
                                + " sessions_ended DESC",
                        (rs, rowNum) ->
                                new DropoffRow(
                                        rs.getString("last_event_name"),
                                        rs.getLong("sessions_ended")));

        List<StudyParticipantRow> studyRows = loadStudyRows();
        StudyComparisonStats stats = statisticsService.computeComparison(studyRows);

        return new AdminAnalyticsDashboardResponse(
                funnel, debugUsage, practice, dropoff, stats, studyRows);
    }

    @Transactional(readOnly = true)
    public String exportStudyCsv() {
        List<StudyParticipantRow> rows = loadStudyRows();
        StringBuilder sb =
                new StringBuilder(
                        "pseudonymous_code,assigned_group,pre_quiz_score,algorithm_slug,status,time_to_pass_seconds,first_attempt_score,attempts_count,confidence_rating\n");
        for (StudyParticipantRow r : rows) {
            sb.append(csvCell(r.pseudonymousCode()))
                    .append(',')
                    .append(csvCell(r.assignedGroup()))
                    .append(',')
                    .append(r.preQuizScore() != null ? r.preQuizScore() : "")
                    .append(',')
                    .append(csvCell(r.algorithmSlug()))
                    .append(',')
                    .append(csvCell(r.status()))
                    .append(',')
                    .append(r.timeToPassSeconds() != null ? r.timeToPassSeconds() : "")
                    .append(',')
                    .append(r.firstAttemptScore() != null ? r.firstAttemptScore() : "")
                    .append(',')
                    .append(r.attemptsCount())
                    .append(',')
                    .append(r.confidenceRating() != null ? r.confidenceRating() : "")
                    .append('\n');
        }
        return sb.toString();
    }

    private List<StudyParticipantRow> loadStudyRows() {
        return jdbcTemplate.query(
                "SELECT pseudonymous_code, assigned_group, pre_quiz_score, algorithm_slug, status,"
                        + " time_to_pass_seconds, first_attempt_score, attempts_count,"
                        + " confidence_rating FROM v_study_participant_summary ORDER BY"
                        + " pseudonymous_code, algorithm_slug",
                (rs, rowNum) ->
                        new StudyParticipantRow(
                                rs.getString("pseudonymous_code"),
                                rs.getString("assigned_group"),
                                (Integer) rs.getObject("pre_quiz_score"),
                                rs.getString("algorithm_slug"),
                                rs.getString("status"),
                                (Long) rs.getObject("time_to_pass_seconds"),
                                (Integer) rs.getObject("first_attempt_score"),
                                rs.getObject("attempts_count") != null
                                        ? rs.getInt("attempts_count")
                                        : 0,
                                (Integer) rs.getObject("confidence_rating")));
    }

    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
