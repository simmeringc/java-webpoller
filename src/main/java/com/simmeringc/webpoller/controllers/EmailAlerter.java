package com.simmeringc.webpoller.controllers;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;

/** Sends change alerts over SMTP using {@link SmtpSettings}. */
public class EmailAlerter {

    private static final String TLS_PROTOCOLS = "TLSv1.3 TLSv1.2";
    private static final String TIMEOUT_MS = "15000";

    private final SmtpSettings settings;
    private final Session session;

    public EmailAlerter(SmtpSettings settings) {
        this.settings = settings;
        this.session = Session.getInstance(properties(settings), authenticator(settings));
    }

    static Properties properties(SmtpSettings settings) {
        Properties props = new Properties();
        props.put("mail.smtp.host", settings.host());
        props.put("mail.smtp.port", Integer.toString(settings.port()));
        props.put("mail.smtp.auth", Boolean.toString(settings.authenticates()));
        props.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
        props.put("mail.smtp.timeout", TIMEOUT_MS);
        props.put("mail.smtp.writetimeout", TIMEOUT_MS);
        switch (settings.security()) {
            case STARTTLS -> {
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.starttls.required", "true");
                props.put("mail.smtp.ssl.protocols", TLS_PROTOCOLS);
                props.put("mail.smtp.ssl.checkserveridentity", "true");
            }
            case SSL -> {
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.ssl.protocols", TLS_PROTOCOLS);
                props.put("mail.smtp.ssl.checkserveridentity", "true");
            }
            case NONE -> {
                // Plain SMTP, for a local test server only.
            }
        }
        return props;
    }

    private static Authenticator authenticator(SmtpSettings settings) {
        if (!settings.authenticates()) {
            return null;
        }
        return new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(settings.username(),
                        settings.password() == null ? "" : settings.password());
            }
        };
    }

    public SmtpSettings settings() {
        return settings;
    }

    /** Sends one alert. Throws {@link MessagingException} so the caller can log the failure. */
    public void send(ChangeAlert alert) throws MessagingException {
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(settings.from()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(alert.recipient()));
        message.setSentDate(Date.from(alert.detectedAt().toInstant()));
        message.setSubject(subject(alert), "UTF-8");
        message.setText(body(alert), "UTF-8");
        Transport.send(message);
    }

    static String subject(ChangeAlert alert) {
        return String.format(Locale.ROOT, "Java WebPoller: %s%% change at %s",
                percent(alert.changePercent()), alert.url());
    }

    static String body(ChangeAlert alert) {
        return String.join("\n",
                "Java WebPoller detected a change.",
                "",
                "Page:      " + alert.url(),
                "Change:    " + percent(alert.changePercent()) + "% (threshold " + percent(alert.thresholdPercent()) + "%)",
                "Detected:  " + alert.detectedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z", Locale.ROOT)),
                "",
                "Open the tracker in Java WebPoller and click Diff to see what changed.",
                "The tracker now compares against this new version of the page.",
                "");
    }

    static String percent(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** What changed, where and when. */
    public record ChangeAlert(String recipient, String url, double changePercent, double thresholdPercent,
                              ZonedDateTime detectedAt) {
    }
}
