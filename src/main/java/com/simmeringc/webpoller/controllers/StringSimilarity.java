package com.simmeringc.webpoller.controllers;

import com.simmeringc.webpoller.structs.SimilarityResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lexical similarity of two pages, based on the Dice coefficient over adjacent letter pairs.
 *
 * <p>Each page is reduced to its visible text with {@link PageText#extract(String)} (markup,
 * scripts and styles are dropped, so tags, attributes, tracking scripts and inline styles do not
 * count as changes), upper-cased and split on whitespace. Every word contributes its adjacent
 * character pairs ("SNAP" gives SN, NA, AP), and a one-character word counts as a single pair so
 * that a changed digit still registers. The similarity is
 * {@code 2 * |pairs1 ∩ pairs2| / (|pairs1| + |pairs2|)}, where the intersection counts repeated
 * pairs as many times as they appear in both pages. Small edits keep pages similar, and
 * reordering whole words barely moves the score.
 *
 * <p>Counting pairs in a hash map keeps this linear in the page size.
 */
public final class StringSimilarity {

    private StringSimilarity() {
    }

    /** Adjacent character pairs of one word: "snap" gives [sn, na, ap], and "7" gives [7]. */
    static List<String> wordPairs(String word) {
        if (word.length() == 1) {
            return List.of(word);
        }
        List<String> pairs = new ArrayList<>(Math.max(0, word.length() - 1));
        for (int i = 0; i < word.length() - 1; i++) {
            pairs.add(word.substring(i, i + 2));
        }
        return pairs;
    }

    /** Pair counts for every word in plain text. */
    static Map<String, Integer> pairCounts(String text) {
        Map<String, Integer> counts = new HashMap<>();
        for (String word : text.toUpperCase(Locale.ROOT).split("\\s+")) {
            for (String pair : wordPairs(word)) {
                counts.merge(pair, 1, Integer::sum);
            }
        }
        return counts;
    }

    /** Compares the visible text of two HTML pages. */
    public static SimilarityResult comparePages(String html1, String html2) {
        return compareText(PageText.extract(html1), PageText.extract(html2));
    }

    /** Compares two plain-text strings. */
    static SimilarityResult compareText(String text1, String text2) {
        Map<String, Integer> pairs1 = pairCounts(text1);
        Map<String, Integer> pairs2 = pairCounts(text2);
        long total1 = pairs1.values().stream().mapToLong(Integer::longValue).sum();
        long total2 = pairs2.values().stream().mapToLong(Integer::longValue).sum();
        if (total1 + total2 == 0) {
            return SimilarityResult.of(100.0);
        }
        long intersection = 0;
        for (Map.Entry<String, Integer> entry : pairs1.entrySet()) {
            Integer other = pairs2.get(entry.getKey());
            if (other != null) {
                intersection += Math.min(entry.getValue(), other);
            }
        }
        return SimilarityResult.of(200.0 * intersection / (total1 + total2));
    }
}
