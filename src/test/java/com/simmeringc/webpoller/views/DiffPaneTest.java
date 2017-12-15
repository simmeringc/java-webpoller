package com.simmeringc.webpoller.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DiffPaneTest {

    @Test
    void marksAddedAndRemovedTextAndEscapesHtml() {
        var diffs = DiffPane.diff("Coffee costs $12\n", "Coffee costs $15 <sale>\n");
        String html = DiffPane.toHtml(diffs);
        assertTrue(html.contains(DiffPane.ADDED_STYLE), html);
        assertTrue(html.contains(DiffPane.REMOVED_STYLE), html);
        assertTrue(html.contains("&lt;sale&gt;"), html);
        assertTrue(html.contains("name=\"" + DiffPane.FIRST_CHANGE + "\""), html);
        assertTrue(DiffPane.summary(diffs).endsWith("removed."));
    }

    @Test
    void identicalTextHasNoChanges() {
        assertTrue(!DiffPane.toHtml(DiffPane.diff("Same\n", "Same\n")).contains(DiffPane.FIRST_CHANGE));
        assertEquals("No text changes.", DiffPane.summary(DiffPane.diff("Same\n", "Same\n")));
    }

    @Test
    void diffsWholeWords() {
        var diffs = DiffPane.diff("House blend: $14.00\nMug: $12.00\n", "House blend: $14.50\nMug: $12.00\n");
        StringBuilder removed = new StringBuilder();
        StringBuilder added = new StringBuilder();
        for (var diff : diffs) {
            switch (diff.operation) {
                case DELETE -> removed.append(diff.text);
                case INSERT -> added.append(diff.text);
                default -> { }
            }
        }
        assertEquals("$14.00", removed.toString());
        assertEquals("$14.50", added.toString());
        assertEquals("1 word added, 1 removed.", DiffPane.summary(diffs));
    }

    @Test
    void prepareBuildsTheHtmlAndSummaryWithoutAWindow() {
        String before = "<html><body><p>House blend: $14.00</p><p>Mug: $12.00</p></body></html>";
        String after = "<html><body><p>House blend: $14.50</p><p>Mug: $12.00</p></body></html>";
        DiffPane.Prepared prepared = DiffPane.prepare(before, after);
        assertTrue(prepared.html().contains(DiffPane.ADDED_STYLE), prepared.html());
        assertEquals("1 word added, 1 removed.", prepared.summary());
    }
}
