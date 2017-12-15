package com.simmeringc.webpoller.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

class TrackerTileTest {

    @Test
    void spinnerImageIsOnTheClasspath() {
        assertNotNull(TrackerTile.class.getResource("/animations/spinner.gif"));
    }

    @Test
    void formatsPercentagesWithoutTrailingZeros() {
        assertEquals("5", TrackerTile.formatPercent(5.0));
        assertEquals("12.35", TrackerTile.formatPercent(12.345));
        assertEquals("0.5", TrackerTile.formatPercent(0.5));
    }
}
