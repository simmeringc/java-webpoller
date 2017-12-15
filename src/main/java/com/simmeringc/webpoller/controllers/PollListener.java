package com.simmeringc.webpoller.controllers;

import com.simmeringc.webpoller.structs.ChangeEvent;

/** Callbacks from a {@link WebPoller}. They run on the poller thread, not the Swing thread. */
public interface PollListener {

    /** After every successful poll, with the difference from the baseline in percent. */
    default void polled(WebPoller poller, double differencePercent) {
    }

    /** The page could not be fetched. The baseline is kept and the next poll tries again. */
    default void fetchFailed(WebPoller poller, String reason) {
    }

    /** An unexpected error ended one poll. The baseline is kept and the next poll still runs. */
    default void pollFailed(WebPoller poller, String reason) {
    }

    /** The difference reached the threshold. The new page is now the baseline. */
    default void changeDetected(WebPoller poller, ChangeEvent change) {
    }

    default void alertSent(WebPoller poller, String recipient) {
    }

    default void alertFailed(WebPoller poller, String recipient, String reason) {
    }
}
