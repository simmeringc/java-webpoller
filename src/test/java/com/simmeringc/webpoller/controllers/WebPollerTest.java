package com.simmeringc.webpoller.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.simmeringc.webpoller.structs.ChangeEvent;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;

class WebPollerTest {

    private static final String URL = "http://localhost:8000/prices.html";
    private static final String V1 = page("Coffee beans cost twelve dollars and tea costs eight dollars today");
    private static final String V1_SAME = page("Coffee beans cost twelve dollars and tea costs eight dollars today");
    private static final String V2 = page("Fresh bread now costs four dollars while butter has sold out completely");
    private static final String V3 = page("Winter sale ends tonight with free shipping across every single order");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T21:30:00Z"), ZoneId.of("UTC"));

    private static String page(String text) {
        return "<html><body><p>" + text + "</p></body></html>";
    }

    /** Returns queued pages in order; a null entry simulates a failed fetch. */
    private static final class QueueFetcher implements PageFetcher {
        private final Deque<String> pages = new ArrayDeque<>();

        QueueFetcher(String... pages) {
            for (String page : pages) {
                this.pages.add(page == null ? "" : page);
            }
        }

        @Override
        public String fetch(String url) throws IOException {
            String page = pages.removeFirst();
            if (page.isEmpty()) {
                throw new IOException("connection refused");
            }
            return page;
        }
    }

    private static final class RecordingAlerter extends EmailAlerter {
        final List<ChangeAlert> sent = new ArrayList<>();

        RecordingAlerter() {
            super(new SmtpSettings("127.0.0.1", 2525, null, null, "webpoller@example.com",
                    SmtpSettings.Security.NONE, "test"));
        }

        @Override
        public void send(ChangeAlert alert) {
            sent.add(alert);
        }
    }

    private static final class RecordingListener implements PollListener {
        final List<String> failures = new ArrayList<>();
        final List<ChangeEvent> changes = new ArrayList<>();
        final List<Double> polls = new ArrayList<>();

        @Override
        public void polled(WebPoller source, double differencePercent) {
            polls.add(differencePercent);
        }

        @Override
        public void fetchFailed(WebPoller source, String reason) {
            failures.add(reason);
        }

        @Override
        public void changeDetected(WebPoller source, ChangeEvent change) {
            changes.add(change);
        }
    }

    @Test
    void unchangedPageIsNotAChange() {
        RecordingAlerter alerter = new RecordingAlerter();
        RecordingListener listener = new RecordingListener();
        WebPoller poller = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(V1_SAME), alerter,
                listener, CLOCK);
        poller.run();
        assertEquals(0.0, poller.differencePercent());
        assertEquals(0, poller.changeCount());
        assertNull(poller.lastChange());
        assertTrue(alerter.sent.isEmpty());
        assertEquals(List.of(0.0), listener.polls);
    }

    @Test
    void changeAlertsWithTheActualDifferenceAndRebaselines() {
        RecordingAlerter alerter = new RecordingAlerter();
        RecordingListener listener = new RecordingListener();
        WebPoller poller = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(V2, V2), alerter,
                listener, CLOCK);

        poller.run();
        assertEquals(1, poller.changeCount());
        ChangeEvent change = poller.lastChange();
        assertSame(V1, change.beforeHtml());
        assertSame(V2, change.afterHtml());
        assertTrue(change.changePercent() >= 5);
        assertSame(V2, poller.baselineHtml());
        assertEquals(1, alerter.sent.size());
        EmailAlerter.ChangeAlert alert = alerter.sent.get(0);
        assertEquals("you@example.com", alert.recipient());
        assertEquals(change.changePercent(), alert.changePercent());
        assertEquals(5, alert.thresholdPercent());
        assertEquals(URL, alert.url());

        poller.run();
        assertEquals(0.0, poller.differencePercent());
        assertEquals(1, poller.changeCount(), "the same page again must not alert twice");
        assertEquals(1, alerter.sent.size());
    }

    @Test
    void alertsReArmAfterEachChange() {
        RecordingAlerter alerter = new RecordingAlerter();
        WebPoller poller = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(V2, V3), alerter,
                null, CLOCK);
        poller.run();
        poller.run();
        assertEquals(2, poller.changeCount());
        assertEquals(2, alerter.sent.size());
        assertSame(V3, poller.baselineHtml());
    }

    @Test
    void smallChangesBelowTheThresholdAreIgnored() {
        RecordingAlerter alerter = new RecordingAlerter();
        WebPoller poller = new WebPoller(URL, "you@example.com", V1, 99.9, new QueueFetcher(V2), alerter,
                null, CLOCK);
        poller.run();
        assertTrue(poller.differencePercent() > 0);
        assertEquals(0, poller.changeCount());
        assertSame(V1, poller.baselineHtml());
        assertSame(V2, poller.latestHtml());
        assertTrue(alerter.sent.isEmpty());
    }

    @Test
    void failedFetchIsReportedAndSkipped() {
        RecordingAlerter alerter = new RecordingAlerter();
        RecordingListener listener = new RecordingListener();
        WebPoller poller = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(null, V1_SAME), alerter,
                listener, CLOCK);
        poller.run();
        assertEquals(List.of("connection refused"), listener.failures);
        assertNull(poller.lastPollAt());
        assertEquals(0, poller.changeCount());
        assertTrue(listener.polls.isEmpty());

        poller.run();
        assertEquals(1, listener.failures.size());
        assertEquals(List.of(0.0), listener.polls);
        assertTrue(alerter.sent.isEmpty());
    }

    @Test
    void noEmailWithoutAddressSettingsOrWhenDisabled() {
        WebPoller noAddress = new WebPoller(URL, "", V1, 5, new QueueFetcher(V2), new RecordingAlerter(), null, CLOCK);
        assertFalse(noAddress.canEmail());
        noAddress.run();
        assertEquals(1, noAddress.changeCount());

        WebPoller noSettings = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(V2), null, null, CLOCK);
        assertFalse(noSettings.canEmail());
        noSettings.run();
        assertEquals(1, noSettings.changeCount());

        RecordingAlerter alerter = new RecordingAlerter();
        WebPoller disabled = new WebPoller(URL, "you@example.com", V1, 5, new QueueFetcher(V2), alerter, null, CLOCK);
        assertTrue(disabled.canEmail());
        disabled.setAlertsEnabled(false);
        disabled.run();
        assertEquals(1, disabled.changeCount());
        assertTrue(alerter.sent.isEmpty());
    }

    @Test
    void unexpectedExceptionIsReportedAndThePollerKeepsWorking() {
        List<String> errors = new ArrayList<>();
        int[] polls = {0};
        PollListener listener = new PollListener() {
            @Override
            public void polled(WebPoller source, double differencePercent) {
                if (polls[0]++ == 0) {
                    throw new IllegalStateException("boom");
                }
            }

            @Override
            public void pollFailed(WebPoller source, String reason) {
                errors.add(reason);
            }
        };
        WebPoller poller = new WebPoller(URL, "", V1, 5, new QueueFetcher(V1_SAME, V2), null, listener, CLOCK);
        poller.run();
        assertEquals(List.of("boom"), errors);
        poller.run();
        assertEquals(1, poller.changeCount());
        assertEquals(2, polls[0]);
    }

    @Test
    void aStoppedPollerDropsAPollThatIsAlreadyRunning() {
        RecordingAlerter alerter = new RecordingAlerter();
        RecordingListener listener = new RecordingListener();
        WebPoller[] holder = new WebPoller[1];
        PageFetcher stopsWhileFetching = url -> {
            holder[0].stop();
            return V2;
        };
        holder[0] = new WebPoller(URL, "you@example.com", V1, 5, stopsWhileFetching, alerter, listener, CLOCK);
        holder[0].run();
        assertEquals(0, holder[0].changeCount());
        assertTrue(alerter.sent.isEmpty());
        assertTrue(listener.changes.isEmpty());
        assertTrue(listener.polls.isEmpty());
        assertSame(V1, holder[0].baselineHtml());
    }

    @Test
    void aStoppedPollerDoesNotFetchAgain() {
        int[] fetches = {0};
        WebPoller poller = new WebPoller(URL, "", V1, 5, url -> {
            fetches[0]++;
            return V2;
        }, null, null, CLOCK);
        poller.stop();
        poller.run();
        assertEquals(0, fetches[0]);
    }

    @Test
    void snapshotKeepsBaselineLatestAndChangeTogether() {
        WebPoller poller = new WebPoller(URL, "", V1, 5, new QueueFetcher(V2, V2), null, null, CLOCK);
        poller.run();
        WebPoller.Snapshot afterChange = poller.snapshot();
        assertSame(V2, afterChange.baselineHtml());
        assertSame(V2, afterChange.latestHtml());
        assertSame(V1, afterChange.lastChange().beforeHtml());
        assertEquals(1, afterChange.changeCount());
        poller.run();
        assertEquals(afterChange.lastChange(), poller.snapshot().lastChange());
        assertEquals(0.0, poller.snapshot().differencePercent());
    }
}
