package com.simmeringc.webpoller.controllers;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Fetches a page from an in-process HTTP server, so the test never depends on the internet. */
class WebRequesterTest {

    private static final String PAGE =
            "<!doctype html><html><head><title>Demo</title></head>"
                    + "<body><h1>Demo page</h1><p>Price: $10</p></body></html>";

    private HttpServer server;
    private String url;

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = PAGE.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void fetchesHtmlFromLocalServer() throws Exception {
        String retrieved = WebRequester.fetch(url);
        assertTrue(retrieved.contains("<h1>Demo page</h1>"), retrieved);
        assertTrue(retrieved.contains("Price: $10"), retrieved);
    }
}
