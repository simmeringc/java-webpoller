package com.simmeringc.webpoller.controllers;

import static com.simmeringc.webpoller.controllers.StringSimilarity.comparePages;

import com.simmeringc.webpoller.structs.ChangeEvent;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * Polls one page. Each run fetches the page, compares it with the baseline and, when the
 * difference reaches the threshold, records a {@link ChangeEvent}, sends an email alert if one is
 * set up, and makes the new page the baseline so the next change can alert again.
 *
 * <p>A failed fetch is reported to the listener and skipped; it never counts as a change. An
 * unexpected exception is reported the same way, so one bad poll never ends the tracker. After
 * {@link #stop()} a poll that is already running finishes quietly: its result is dropped and no
 * alert is sent.
 */
public class WebPoller implements Runnable {

    /** Everything a reader of this poller sees, replaced as one unit so a read is never torn. */
    public record Snapshot(String baselineHtml, String latestHtml, double differencePercent,
                           ChangeEvent lastChange, int changeCount, ZonedDateTime lastPollAt) {
    }

    private final String url;
    private final String email;
    private final double thresholdPercent;
    private final PageFetcher fetcher;
    private final EmailAlerter alerter;
    private final PollListener listener;
    private final Clock clock;

    private volatile boolean alertsEnabled = true;
    private volatile boolean stopped;
    private volatile Snapshot snapshot;

    /**
     * @param baselineHtml the page as it was when tracking started
     * @param alerter      sends email alerts, or null when SMTP is not configured
     */
    public WebPoller(String url, String email, String baselineHtml, double thresholdPercent,
                     PageFetcher fetcher, EmailAlerter alerter, PollListener listener, Clock clock) {
        this.url = Objects.requireNonNull(url);
        this.email = email == null ? "" : email.strip();
        Objects.requireNonNull(baselineHtml);
        this.snapshot = new Snapshot(baselineHtml, baselineHtml, 0.0, null, 0, null);
        this.thresholdPercent = thresholdPercent;
        this.fetcher = Objects.requireNonNull(fetcher);
        this.alerter = alerter;
        this.listener = listener == null ? new PollListener() { } : listener;
        this.clock = clock == null ? Clock.systemDefaultZone() : clock;
    }

    @Override
    public synchronized void run() {
        if (stopped) {
            return;
        }
        try {
            poll();
        } catch (RuntimeException ex) {
            reportQuietly(reason(ex));
        }
    }

    private void poll() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        String html;
        try {
            html = fetcher.fetch(url);
        } catch (Exception ex) {
            if (!stopped) {
                listener.fetchFailed(this, reason(ex));
            }
            return;
        }
        if (stopped) {
            return;
        }
        if (html == null) {
            listener.fetchFailed(this, "empty response");
            return;
        }
        Snapshot before = snapshot;
        double difference = comparePages(before.baselineHtml(), html).difference();
        if (difference < thresholdPercent) {
            snapshot = new Snapshot(before.baselineHtml(), html, difference, before.lastChange(),
                    before.changeCount(), now);
            listener.polled(this, difference);
            return;
        }
        ChangeEvent change = new ChangeEvent(before.baselineHtml(), html, difference, now);
        snapshot = new Snapshot(html, html, difference, change, before.changeCount() + 1, now);
        listener.changeDetected(this, change);
        sendAlert(change);
        listener.polled(this, difference);
    }

    private void reportQuietly(String reason) {
        try {
            listener.pollFailed(this, reason);
        } catch (RuntimeException ignored) {
            // A broken listener must not end the schedule either.
        }
    }

    private void sendAlert(ChangeEvent change) {
        if (!canEmail() || !alertsEnabled) {
            return;
        }
        try {
            alerter.send(new EmailAlerter.ChangeAlert(email, url, change.changePercent(), thresholdPercent,
                    change.detectedAt()));
            listener.alertSent(this, email);
        } catch (Exception ex) {
            listener.alertFailed(this, email, reason(ex));
        }
    }

    private static String reason(Exception ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? ex.getClass().getSimpleName() : message;
    }

    /** True when there is both an address and SMTP settings to send with. */
    public boolean canEmail() {
        return alerter != null && !email.isEmpty();
    }

    public void setAlertsEnabled(boolean enabled) {
        this.alertsEnabled = enabled;
    }

    /** Ends this poller. A poll that is already running drops its result, and later runs do nothing. */
    public void stop() {
        stopped = true;
    }

    /** The baseline, latest page, last change and counters, all from the same moment. */
    public Snapshot snapshot() {
        return snapshot;
    }

    public String baselineHtml() {
        return snapshot.baselineHtml();
    }

    public String latestHtml() {
        return snapshot.latestHtml();
    }

    /** Difference between the baseline and the latest fetch, as of the last poll. */
    public double differencePercent() {
        return snapshot.differencePercent();
    }

    /** The most recent change that reached the threshold, or null. */
    public ChangeEvent lastChange() {
        return snapshot.lastChange();
    }

    public int changeCount() {
        return snapshot.changeCount();
    }

    /** When the last successful poll ran, or null before the first one. */
    public ZonedDateTime lastPollAt() {
        return snapshot.lastPollAt();
    }
}
