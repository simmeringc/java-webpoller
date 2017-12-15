package com.simmeringc.webpoller.controllers;

import java.io.IOException;

/** Downloads the HTML of a page. {@link WebRequester#fetch(String)} is the real one. */
@FunctionalInterface
public interface PageFetcher {

    String fetch(String url) throws IOException;
}
