package com.simmeringc.webpoller.structs;

import java.time.ZonedDateTime;

/**
 * One detected change: the page before and after, and how much it changed.
 *
 * @param beforeHtml    the baseline the page was compared against
 * @param afterHtml     the page that crossed the threshold
 * @param changePercent difference in percent, rounded to two decimals
 * @param detectedAt    when the poll that found it ran
 */
public record ChangeEvent(String beforeHtml, String afterHtml, double changePercent, ZonedDateTime detectedAt) {
}
