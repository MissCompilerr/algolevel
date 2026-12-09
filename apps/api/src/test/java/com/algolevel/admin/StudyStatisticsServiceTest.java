package com.algolevel.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyComparisonStats;
import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyParticipantRow;
import com.algolevel.admin.service.StudyStatisticsService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StudyStatisticsServiceTest {

    private final StudyStatisticsService service = new StudyStatisticsService();

    @Test
    void computesMedianIqrBootstrapCiMannWhitneyAndSmallSampleWarning() {
        List<StudyParticipantRow> rows =
                List.of(
                        new StudyParticipantRow(
                                "P-1", "A", 50, "binary-search", "PASSED", 300L, 60, 2, 4),
                        new StudyParticipantRow(
                                "P-2", "A", 50, "binary-search", "PASSED", 360L, 80, 1, 4),
                        new StudyParticipantRow(
                                "P-3", "A", 75, "binary-search", "PASSED", 420L, 80, 1, 3),
                        new StudyParticipantRow(
                                "P-4", "B", 50, "binary-search", "PASSED", 180L, 80, 1, 5),
                        new StudyParticipantRow(
                                "P-5", "B", 50, "binary-search", "PASSED", 200L, 100, 1, 5),
                        new StudyParticipantRow(
                                "P-6", "B", 75, "binary-search", "PASSED", 220L, 100, 1, 4));

        StudyComparisonStats stats = service.computeComparison(rows);
        assertThat(stats.groupA().medianTimeSeconds()).isEqualTo(360.0);
        assertThat(stats.groupB().medianTimeSeconds()).isEqualTo(200.0);
        assertThat(stats.medianDiffSeconds()).isEqualTo(160.0);
        assertThat(stats.bootstrapCiLowSeconds())
                .isLessThanOrEqualTo(stats.bootstrapCiHighSeconds());
        assertThat(stats.mannWhitneyU()).isEqualTo(0.0);
        assertThat(stats.smallSampleWarning()).isTrue();
        assertThat(stats.notice()).contains("too small to conclude");
    }

    @Test
    void clearsSmallSampleWarningWhenBothGroupsHaveTenOrMorePassed() {
        List<StudyParticipantRow> rows = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            rows.add(
                    new StudyParticipantRow(
                            "P-A" + i,
                            "A",
                            50,
                            "binary-search",
                            "PASSED",
                            300L + i * 10L,
                            80,
                            1,
                            4));
            rows.add(
                    new StudyParticipantRow(
                            "P-B" + i,
                            "B",
                            50,
                            "binary-search",
                            "PASSED",
                            180L + i * 5L,
                            90,
                            1,
                            5));
        }
        StudyComparisonStats stats = service.computeComparison(rows);
        assertThat(stats.smallSampleWarning()).isFalse();
        assertThat(stats.groupA().passedCount()).isEqualTo(10);
        assertThat(stats.groupB().passedCount()).isEqualTo(10);
    }
}
