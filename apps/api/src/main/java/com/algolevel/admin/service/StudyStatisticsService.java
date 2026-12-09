package com.algolevel.admin.service;

import com.algolevel.admin.dto.AdminAnalyticsDtos.GroupSummary;
import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyComparisonStats;
import com.algolevel.admin.dto.AdminAnalyticsDtos.StudyParticipantRow;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.springframework.stereotype.Service;

@Service
public class StudyStatisticsService {

    public static final int SMALL_SAMPLE_THRESHOLD = 10;

    public StudyComparisonStats computeComparison(List<StudyParticipantRow> rows) {
        List<StudyParticipantRow> groupARows =
                rows.stream().filter(r -> "A".equals(r.assignedGroup())).toList();
        List<StudyParticipantRow> groupBRows =
                rows.stream().filter(r -> "B".equals(r.assignedGroup())).toList();

        List<Double> timesA =
                groupARows.stream()
                        .filter(r -> "PASSED".equals(r.status()) && r.timeToPassSeconds() != null)
                        .map(r -> r.timeToPassSeconds().doubleValue())
                        .sorted()
                        .toList();
        List<Double> timesB =
                groupBRows.stream()
                        .filter(r -> "PASSED".equals(r.status()) && r.timeToPassSeconds() != null)
                        .map(r -> r.timeToPassSeconds().doubleValue())
                        .sorted()
                        .toList();

        GroupSummary summaryA = summarize("A", groupARows.size(), timesA);
        GroupSummary summaryB = summarize("B", groupBRows.size(), timesB);

        Double medianDiff = null;
        Double ciLow = null;
        Double ciHigh = null;
        Double uStat = null;
        Double pApprox = null;

        if (!timesA.isEmpty() && !timesB.isEmpty()) {
            medianDiff = round2(summaryA.medianTimeSeconds() - summaryB.medianTimeSeconds());
            double[] ci = bootstrapMedianDiffCI(timesA, timesB, 1000, 42L);
            ciLow = round2(ci[0]);
            ciHigh = round2(ci[1]);
            double[] mw = mannWhitneyU(timesA, timesB);
            uStat = round2(mw[0]);
            pApprox = round4(mw[1]);
        }

        boolean smallSample =
                timesA.size() < SMALL_SAMPLE_THRESHOLD || timesB.size() < SMALL_SAMPLE_THRESHOLD;
        String notice =
                smallSample
                        ? "n is too small to conclude (fewer than 10 completed sessions per group)"
                        : "Minimum sample size met (n >= 10 completed sessions per group)";

        return new StudyComparisonStats(
                summaryA, summaryB, medianDiff, ciLow, ciHigh, uStat, pApprox, smallSample, notice);
    }

    private GroupSummary summarize(String group, int totalN, List<Double> sortedTimes) {
        int passed = sortedTimes.size();
        double completionRate = totalN == 0 ? 0.0 : round4((double) passed / totalN);
        if (sortedTimes.isEmpty()) {
            return new GroupSummary(group, totalN, 0, completionRate, null, null, null);
        }
        double median = round2(percentile(sortedTimes, 50.0));
        double mean =
                round2(sortedTimes.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
        double iqr = round2(percentile(sortedTimes, 75.0) - percentile(sortedTimes, 25.0));
        return new GroupSummary(group, totalN, passed, completionRate, median, mean, iqr);
    }

    public double percentile(List<Double> sorted, double pct) {
        if (sorted.isEmpty()) {
            return 0.0;
        }
        if (sorted.size() == 1) {
            return sorted.get(0);
        }
        double pos = (pct / 100.0) * (sorted.size() - 1);
        int lower = (int) Math.floor(pos);
        int upper = (int) Math.ceil(pos);
        if (lower == upper) {
            return sorted.get(lower);
        }
        double weight = pos - lower;
        return sorted.get(lower) * (1.0 - weight) + sorted.get(upper) * weight;
    }

    public double[] bootstrapMedianDiffCI(
            List<Double> a, List<Double> b, int iterations, long seed) {
        Random rng = new Random(seed);
        List<Double> diffs = new ArrayList<>(iterations);
        for (int i = 0; i < iterations; i++) {
            List<Double> sampleA = resample(a, rng);
            List<Double> sampleB = resample(b, rng);
            Collections.sort(sampleA);
            Collections.sort(sampleB);
            diffs.add(percentile(sampleA, 50.0) - percentile(sampleB, 50.0));
        }
        Collections.sort(diffs);
        return new double[] {percentile(diffs, 2.5), percentile(diffs, 97.5)};
    }

    private List<Double> resample(List<Double> src, Random rng) {
        List<Double> out = new ArrayList<>(src.size());
        for (int i = 0; i < src.size(); i++) {
            out.add(src.get(rng.nextInt(src.size())));
        }
        return out;
    }

    public double[] mannWhitneyU(List<Double> a, List<Double> b) {
        int n1 = a.size();
        int n2 = b.size();
        double u1 = 0.0;
        for (double va : a) {
            for (double vb : b) {
                if (va < vb) {
                    u1 += 1.0;
                } else if (va == vb) {
                    u1 += 0.5;
                }
            }
        }
        double u2 = (double) n1 * n2 - u1;
        double u = Math.min(u1, u2);
        double meanU = ((double) n1 * n2) / 2.0;
        double stdU = Math.sqrt(((double) n1 * n2 * (n1 + n2 + 1.0)) / 12.0);
        if (stdU == 0.0) {
            return new double[] {u, 1.0};
        }
        double z = Math.abs(u - meanU) / stdU;
        double p = 2.0 * (1.0 - normalCdf(z));
        return new double[] {u, Math.min(1.0, Math.max(0.0, p))};
    }

    private double normalCdf(double z) {
        // Abramowitz & Stegun approximation
        double t = 1.0 / (1.0 + 0.2316419 * Math.abs(z));
        double d = 0.3989422804014327 * Math.exp(-z * z / 2.0);
        double prob =
                d
                        * t
                        * (0.31938153
                                + t
                                        * (-0.356563782
                                                + t
                                                        * (1.781477937
                                                                + t
                                                                        * (-1.821255978
                                                                                + t
                                                                                        * 1.330274429))));
        return z > 0 ? 1.0 - prob : prob;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private double round4(double val) {
        return Math.round(val * 10000.0) / 10000.0;
    }
}
