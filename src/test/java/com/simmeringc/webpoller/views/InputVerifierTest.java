package com.simmeringc.webpoller.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.simmeringc.webpoller.views.InputVerifier.InvalidInputException;
import com.simmeringc.webpoller.views.InputVerifier.TrackerRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class InputVerifierTest {

    @Test
    void acceptsValidInputAndTrimsIt() throws Exception {
        TrackerRequest request = InputVerifier.verifyInput(" http://localhost:8000/prices.html ",
                " you@example.com ", " 2.5 ", " 10 ");
        assertEquals("http://localhost:8000/prices.html", request.url());
        assertEquals("you@example.com", request.email());
        assertEquals(2.5, request.thresholdPercent());
        assertEquals(10, request.intervalSeconds());
    }

    @Test
    void emailIsOptional() throws Exception {
        assertEquals("", InputVerifier.verifyInput("https://example.com/", "", "5", "60").email());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "''|''|5|10",
        "example.com|''|5|10",
        "ftp://example.com/|''|5|10",
        "https://|''|5|10",
        "https://example.com/|not-an-email|5|10",
        "https://example.com/|you@localhost|5|10",
        "https://example.com/|''|0|10",
        "https://example.com/|''|101|10",
        "https://example.com/|''|five|10",
        "https://example.com/|''|5|0",
        "https://example.com/|''|5|86401",
        "https://example.com/|''|5|1.5",
    })
    void rejectsInvalidInput(String url, String email, String threshold, String interval) {
        assertThrows(InvalidInputException.class, () -> InputVerifier.verifyInput(url, email, threshold, interval));
    }
}
