package com.simmeringc.webpoller.util;

/** Small string helpers used by the UI. */
public final class Text {

    private Text() {
    }

    /** Shortens {@code value} to at most {@code maxWidth} characters, ending in "..." when cut. */
    public static String abbreviate(String value, int maxWidth) {
        if (value == null || value.length() <= maxWidth) {
            return value;
        }
        if (maxWidth < 4) {
            return value.substring(0, maxWidth);
        }
        return value.substring(0, maxWidth - 3) + "...";
    }
}
