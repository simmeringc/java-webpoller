package com.simmeringc.webpoller.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class EmailAlerterTest {

    private static final EmailAlerter.ChangeAlert ALERT = new EmailAlerter.ChangeAlert(
            "alerts@example.com", "http://localhost:8000/prices.html", 12.345, 5,
            ZonedDateTime.of(2026, 12, 8, 21, 30, 0, 0, ZoneId.of("UTC")));

    @Test
    void sendsTheActualChangeNotTheThreshold() throws Exception {
        try (FakeSmtpServer server = new FakeSmtpServer()) {
            SmtpSettings settings = new SmtpSettings("127.0.0.1", server.port(), null, null,
                    "webpoller@example.com", SmtpSettings.Security.NONE, "test");
            new EmailAlerter(settings).send(ALERT);
            assertEquals(1, server.messages().size());
            String raw = server.messages().get(0);
            assertTrue(raw.contains("Subject: Java WebPoller: 12.35% change at http://localhost:8000/prices.html"), raw);
            assertTrue(raw.contains("Change:    12.35% (threshold 5.00%)"), raw);
            assertTrue(raw.contains("To: alerts@example.com"), raw);
            assertTrue(raw.contains("From: webpoller@example.com"), raw);
        }
    }

    @Test
    void starttlsIsRequiredAndUsesModernTls() {
        Properties props = EmailAlerter.properties(new SmtpSettings("smtp.example.com", 587, "u", "p",
                "u@example.com", SmtpSettings.Security.STARTTLS, "test"));
        assertEquals("true", props.get("mail.smtp.starttls.required"));
        assertEquals("TLSv1.3 TLSv1.2", props.get("mail.smtp.ssl.protocols"));
        assertEquals("true", props.get("mail.smtp.ssl.checkserveridentity"));
        assertEquals("true", props.get("mail.smtp.auth"));
    }

    @Test
    void sslModeEnablesImplicitTls() {
        Properties props = EmailAlerter.properties(new SmtpSettings("smtp.example.com", 465, "u", "p",
                "u@example.com", SmtpSettings.Security.SSL, "test"));
        assertEquals("true", props.get("mail.smtp.ssl.enable"));
        assertEquals("TLSv1.3 TLSv1.2", props.get("mail.smtp.ssl.protocols"));
    }
}
