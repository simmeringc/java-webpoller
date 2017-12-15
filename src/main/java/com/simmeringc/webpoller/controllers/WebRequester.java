package com.simmeringc.webpoller.controllers;

import java.io.IOException;
import org.jsoup.Jsoup;

/** Fetches a page with jsoup. */
public final class WebRequester {

    static final String USER_AGENT = "Java WebPoller/1.0 (+https://github.com/simmeringc/java-webpoller)";
    static final int TIMEOUT_MS = 15_000;
    static final int MAX_BODY_BYTES = 5 * 1024 * 1024;

    private WebRequester() {
    }

    /** Returns the page HTML, or throws with a short reason (HTTP status, timeout, bad host). */
    public static String fetch(String url) throws IOException {
        return Jsoup.connect(url)
                .userAgent(USER_AGENT)
                .timeout(TIMEOUT_MS)
                .maxBodySize(MAX_BODY_BYTES)
                .followRedirects(true)
                .get()
                .html();
    }
}
