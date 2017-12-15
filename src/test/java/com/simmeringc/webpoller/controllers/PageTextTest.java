package com.simmeringc.webpoller.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PageTextTest {

    @Test
    void keepsVisibleTextOneBlockPerLine() {
        String html = "<html><head><title>Prices</title><style>p{color:red}</style>"
                + "<script>var tracking = 1;</script></head><body><h1>Demo store</h1>\n"
                + "<p>Coffee &amp; tea:   <b>$12</b></p><ul><li>One</li><li>Two</li></ul>"
                + "<noscript>Enable JS</noscript><table><tr><td>A</td><td>B</td></tr></table></body></html>";
        assertEquals("Demo store\nCoffee & tea: $12\nOne\nTwo\nA\nB\n", PageText.extract(html));
    }

    @Test
    void emptyInputGivesEmptyText() {
        assertEquals("", PageText.extract(null));
        assertEquals("", PageText.extract("  "));
    }
}
