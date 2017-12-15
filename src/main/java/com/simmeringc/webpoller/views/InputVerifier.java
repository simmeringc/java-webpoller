package com.simmeringc.webpoller.views;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Checks the form fields and turns them into a {@link TrackerRequest}. */
public final class InputVerifier {

    static final int MAX_INTERVAL_SECONDS = 86_400;

    private InputVerifier() {
    }

    /** Valid input for a new tracker. {@code email} is empty when alerts are not wanted. */
    public record TrackerRequest(String url, String email, double thresholdPercent, long intervalSeconds) {
    }

    /** Thrown with a message that can be shown to the user as is. */
    public static class InvalidInputException extends Exception {
        private static final long serialVersionUID = 1L;

        InvalidInputException(String message) {
            super(message);
        }
    }

    public static TrackerRequest verifyInput(String url, String email, String threshold, String interval)
            throws InvalidInputException {
        return new TrackerRequest(verifyUrl(url), verifyEmail(email), verifyThreshold(threshold),
                verifyInterval(interval));
    }

    static String verifyUrl(String text) throws InvalidInputException {
        String url = text == null ? "" : text.strip();
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null) {
                return url;
            }
        } catch (URISyntaxException ex) {
            // fall through to the message below
        }
        throw new InvalidInputException("Invalid URL. Use the full http:// or https:// address from your browser.");
    }

    static String verifyEmail(String text) throws InvalidInputException {
        String email = text == null ? "" : text.strip();
        if (email.isEmpty()) {
            return "";
        }
        try {
            new InternetAddress(email, true).validate();
            if (email.contains("@") && email.substring(email.indexOf('@')).contains(".")) {
                return email;
            }
        } catch (AddressException ex) {
            // fall through
        }
        throw new InvalidInputException("Invalid email. Enter one address, or leave it empty for no alerts.");
    }

    static double verifyThreshold(String text) throws InvalidInputException {
        try {
            double value = Double.parseDouble(text == null ? "" : text.strip());
            if (value > 0 && value <= 100) {
                return value;
            }
        } catch (NumberFormatException ex) {
            // fall through
        }
        throw new InvalidInputException("Invalid threshold. Enter a percentage above 0 and up to 100, such as 5.");
    }

    static long verifyInterval(String text) throws InvalidInputException {
        try {
            long value = Long.parseLong(text == null ? "" : text.strip());
            if (value >= 1 && value <= MAX_INTERVAL_SECONDS) {
                return value;
            }
        } catch (NumberFormatException ex) {
            // fall through
        }
        throw new InvalidInputException("Invalid interval. Enter whole seconds from 1 to 86400.");
    }
}
