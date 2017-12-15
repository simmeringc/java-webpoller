package com.simmeringc.webpoller.controllers;

import static com.simmeringc.webpoller.controllers.StringSimilarity.comparePages;
import static com.simmeringc.webpoller.controllers.StringSimilarity.compareText;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class StringSimilarityTest {

    @Test
    void equalStrings() {
        String text = "Example Domain This domain is for use in documentation examples.";
        assertEquals(100.0, compareText(text, text).similarity());
        assertEquals(0.0, compareText(text, text).difference());
    }

    @Test
    void halfDifference() {
        assertEquals(50.0, compareText("abcd", "ab").similarity());
    }

    @Test
    void thirdDifference() {
        assertEquals(33.33, compareText("abcdef", "ab").similarity());
    }

    @Test
    void wordVariance() {
        // The README example: FRANCE and FRENCH share FR and NC, 2 * 2 / (5 + 5) = 40%.
        assertEquals(40.0, compareText("france", "french").similarity());
    }

    @Test
    void unequalDifference() {
        assertEquals(57.14, compareText("abcdef", "abc").similarity());
    }

    @Test
    void similarStrings() {
        assertEquals(52.17, compareText("america", "united states of america").similarity());
    }

    @Test
    void caseIsIgnored() {
        assertEquals(100.0, compareText("Price: $10", "PRICE: $10").similarity());
    }

    @Test
    void wordOrderBarelyMatters() {
        assertEquals(100.0, compareText("alpha beta gamma", "gamma alpha beta").similarity());
    }

    @Test
    void repeatedPairsCountOnlyAsOftenAsTheyAppearInBoth() {
        // AA appears twice on the left and once on the right: 2 * 1 / (2 + 1) = 66.67%.
        assertEquals(66.67, compareText("aaa", "aa").similarity());
    }

    @Test
    void emptyPagesAreIdentical() {
        assertEquals(100.0, compareText("", "").similarity());
        assertEquals(0.0, compareText("", "something").similarity());
    }

    @Test
    void wordPairs() {
        assertEquals(List.of("sn", "na", "ap"), StringSimilarity.wordPairs("snap"));
        assertEquals(List.of("a"), StringSimilarity.wordPairs("a"));
        assertEquals(List.of(), StringSimilarity.wordPairs(""));
    }

    @Test
    void largePagesStayFast() {
        StringBuilder a = new StringBuilder();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 100_000; i++) {
            a.append("word").append(i).append(' ');
            b.append("word").append(i % 2 == 0 ? i : i + 7).append(' ');
        }
        double similarity = assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> compareText(a.toString(), b.toString()).similarity());
        assertTrue(similarity > 80 && similarity < 100, "similarity " + similarity);
    }

    @Test
    void pagesAreComparedOnVisibleTextOnly() {
        String before = "<html><head><style>p{color:red}</style></head><body><p>Price: $10</p></body></html>";
        String after = "<html><head><script>var id = 42;</script></head><body><p class=\"x\">Price: $10</p></body></html>";
        assertEquals(100.0, comparePages(before, after).similarity());
    }

    @Test
    void wordsInSeparateElementsStaySeparate() {
        assertEquals(compareText("Head Tom", "Head Tim").similarity(),
                comparePages("<h1>Head</h1><p>Tom</p>", "<h1>Head</h1><p>Tim</p>").similarity());
    }

    @Test
    void aChangedSingleDigitIsAChange() {
        assertTrue(compareText("Score: 3 points, 7 comments", "Score: 4 points, 9 comments").difference() > 0);
        assertTrue(compareText("Price $ 3", "Price $ 9").difference() > 0);
        assertTrue(comparePages("<p>Score: 3 points</p>", "<p>Score: 4 points</p>").difference() > 0);
    }

    @Test
    void anUnchangedSingleCharacterWordIsNotAChange() {
        assertEquals(0.0, compareText("Price $ 3", "Price $ 3").difference());
    }
}
