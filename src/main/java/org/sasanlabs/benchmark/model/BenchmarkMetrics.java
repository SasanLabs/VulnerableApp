package org.sasanlabs.benchmark.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Classification counts and derived accuracy metrics computed by the benchmark comparator.
 *
 * <p>Division-by-zero cases (for example, when {@code truePositives + falsePositives == 0} or
 * {@code falsePositives + trueNegatives == 0}) are guarded and reported as {@code 0.0}.
 */
public class BenchmarkMetrics {

    @JsonProperty("truePositives")
    private final int truePositives;

    @JsonProperty("falseNegatives")
    private final int falseNegatives;

    @JsonProperty("falsePositives")
    private final int falsePositives;

    @JsonProperty("trueNegatives")
    private final int trueNegatives;

    @JsonProperty("precision")
    private final double precision;

    @JsonProperty("recall")
    private final double recall;

    @JsonProperty("falsePositiveRate")
    private final double falsePositiveRate;

    @JsonProperty("f1Score")
    private final double f1Score;

    public BenchmarkMetrics(
            @JsonProperty("truePositives") int truePositives,
            @JsonProperty("falseNegatives") int falseNegatives,
            @JsonProperty("falsePositives") int falsePositives,
            @JsonProperty("trueNegatives") int trueNegatives,
            @JsonProperty("precision") double precision,
            @JsonProperty("recall") double recall,
            @JsonProperty("falsePositiveRate") double falsePositiveRate,
            @JsonProperty("f1Score") double f1Score) {
        this.truePositives = truePositives;
        this.falseNegatives = falseNegatives;
        this.falsePositives = falsePositives;
        this.trueNegatives = trueNegatives;
        this.precision = precision;
        this.recall = recall;
        this.falsePositiveRate = falsePositiveRate;
        this.f1Score = f1Score;
    }

    /**
     * Computes {@code precision}, {@code recall}, {@code falsePositiveRate}, and {@code f1Score}
     * from confusion-matrix counts, returning {@code 0.0} when a denominator is zero.
     */
    public static BenchmarkMetrics of(
            int truePositives, int falseNegatives, int falsePositives, int trueNegatives) {
        double precision =
                (truePositives + falsePositives == 0)
                        ? 0.0
                        : (double) truePositives / (truePositives + falsePositives);
        double recall =
                (truePositives + falseNegatives == 0)
                        ? 0.0
                        : (double) truePositives / (truePositives + falseNegatives);
        double falsePositiveRate =
                (falsePositives + trueNegatives == 0)
                        ? 0.0
                        : (double) falsePositives / (falsePositives + trueNegatives);
        double f1Score =
                (precision + recall == 0.0)
                        ? 0.0
                        : 2.0 * (precision * recall) / (precision + recall);
        return new BenchmarkMetrics(
                truePositives,
                falseNegatives,
                falsePositives,
                trueNegatives,
                precision,
                recall,
                falsePositiveRate,
                f1Score);
    }

    public int getTruePositives() {
        return truePositives;
    }

    public int getFalseNegatives() {
        return falseNegatives;
    }

    public int getFalsePositives() {
        return falsePositives;
    }

    public int getTrueNegatives() {
        return trueNegatives;
    }

    public double getPrecision() {
        return precision;
    }

    public double getRecall() {
        return recall;
    }

    public double getFalsePositiveRate() {
        return falsePositiveRate;
    }

    public double getF1Score() {
        return f1Score;
    }
}
