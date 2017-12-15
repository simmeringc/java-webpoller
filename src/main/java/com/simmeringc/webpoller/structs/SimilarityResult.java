package com.simmeringc.webpoller.structs;

/**
 * Result of comparing two pages, in percent.
 *
 * @param rawSimilarity unrounded similarity from 0 to 100
 */
public record SimilarityResult(double rawSimilarity) {

    public static SimilarityResult of(double rawSimilarity) {
        return new SimilarityResult(rawSimilarity);
    }

    /** Similarity rounded to two decimals. */
    public double similarity() {
        return round(rawSimilarity);
    }

    /** Unrounded difference, {@code 100 - similarity}. */
    public double rawDifference() {
        return 100.0 - rawSimilarity;
    }

    /** Difference rounded to two decimals. This is the "Diff" a tracker shows. */
    public double difference() {
        return round(rawDifference());
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
