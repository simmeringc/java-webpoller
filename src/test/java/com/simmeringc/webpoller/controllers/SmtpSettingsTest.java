package com.simmeringc.webpoller.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmtpSettingsTest {

    @TempDir
    Path dir;

    @Test
    void noHostMeansAlertsOff() {
        assertTrue(SmtpSettings.load(Map.of(), dir.resolve("missing.properties")).isEmpty());
    }

    @Test
    void readsFileAndDefaultsSenderAndPort() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=smtp.example.com\nsmtp.username=me@example.com\nsmtp.password=secret\n");
        SmtpSettings settings = SmtpSettings.load(Map.of(), file).orElseThrow();
        assertEquals("smtp.example.com", settings.host());
        assertEquals(587, settings.port());
        assertEquals(SmtpSettings.Security.STARTTLS, settings.security());
        assertEquals("me@example.com", settings.from());
        assertTrue(settings.authenticates());
    }

    @Test
    void environmentWinsOverFile() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=file.example.com\nsmtp.from=file@example.com\n");
        SmtpSettings settings = SmtpSettings.load(Map.of(
                "WEBPOLLER_SMTP_HOST", "env.example.com",
                "WEBPOLLER_SMTP_SECURITY", "ssl"), file).orElseThrow();
        assertEquals("env.example.com", settings.host());
        assertEquals(465, settings.port());
        assertEquals("file@example.com", settings.from());
        assertFalse(settings.authenticates());
    }

    @Test
    void configEnvVariablePointsAtAnotherFile() throws Exception {
        Path other = dir.resolve("other.properties");
        Files.writeString(other, "smtp.host=localhost\nsmtp.port=2525\nsmtp.security=none\nsmtp.from=a@example.com\n");
        SmtpSettings settings = SmtpSettings.load(Map.of("WEBPOLLER_CONFIG", other.toString()),
                dir.resolve("missing.properties")).orElseThrow();
        assertEquals(2525, settings.port());
        assertEquals(SmtpSettings.Security.NONE, settings.security());
    }

    @Test
    void describeNeverShowsThePassword() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=h\nsmtp.username=u@example.com\nsmtp.password=hunter2\n");
        SmtpSettings settings = SmtpSettings.load(Map.of(), file).orElseThrow();
        assertFalse(settings.describe().contains("hunter2"));
        assertFalse(settings.toString().contains("hunter2"));
    }

    @Test
    void hostWithoutASenderIsAnErrorNotSilentlyOff() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=smtp.example.com\nsmtp.password=secret\n");
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> SmtpSettings.load(Map.of(), file));
        assertTrue(error.getMessage().contains("sender"), error.getMessage());
    }

    @Test
    void aMissingWebpollerConfigFileIsAnError() {
        Path missing = dir.resolve("nope.properties");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> SmtpSettings.load(Map.of("WEBPOLLER_CONFIG", missing.toString()), dir.resolve("default.properties")));
        assertTrue(error.getMessage().contains("WEBPOLLER_CONFIG"), error.getMessage());
        assertTrue(error.getMessage().contains("nope.properties"), error.getMessage());
    }

    @Test
    void aBlankWebpollerConfigFallsBackToTheDefaultFile() {
        assertTrue(SmtpSettings.load(Map.of("WEBPOLLER_CONFIG", "  "), dir.resolve("missing.properties")).isEmpty());
    }

    @Test
    void portMustBeInRange() throws Exception {
        for (String port : new String[] {"0", "-1", "65536", "99999", "abc", "25.5"}) {
            Path file = dir.resolve("port.properties");
            Files.writeString(file, "smtp.host=h\nsmtp.from=a@example.com\nsmtp.port=" + port + "\n");
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> SmtpSettings.load(Map.of(), file), port);
            assertTrue(error.getMessage().contains("smtp.port"), error.getMessage());
        }
        Path file = dir.resolve("ok.properties");
        Files.writeString(file, "smtp.host=h\nsmtp.from=a@example.com\nsmtp.port=65535\n");
        assertEquals(65535, SmtpSettings.load(Map.of(), file).orElseThrow().port());
    }

    @Test
    void backslashesInThePasswordAreKept() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=h\nsmtp.username=u@example.com\nsmtp.password=ab\\cd\\\\ef=g #x\n");
        assertEquals("ab\\cd\\\\ef=g #x", SmtpSettings.load(Map.of(), file).orElseThrow().password());
    }

    @Test
    void aBlankEnvironmentVariableDoesNotHideTheFileValue() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=file.example.com\nsmtp.username=u@example.com\nsmtp.password=from-file\n");
        SmtpSettings settings = SmtpSettings.load(Map.of(
                "WEBPOLLER_SMTP_PASSWORD", "",
                "WEBPOLLER_SMTP_HOST", "   "), file).orElseThrow();
        assertEquals("from-file", settings.password());
        assertEquals("file.example.com", settings.host());
    }

    @Test
    void commentsAndBlankLinesAreSkippedAndBadLinesAreReported() throws Exception {
        Path good = dir.resolve("good.properties");
        Files.writeString(good, "# a comment\n\n  smtp.host = h \nsmtp.from=a@example.com\n");
        assertEquals("h", SmtpSettings.load(Map.of(), good).orElseThrow().host());

        Path bad = dir.resolve("bad.properties");
        Files.writeString(bad, "smtp.host=h\nthis is not a setting\n");
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> SmtpSettings.load(Map.of(), bad));
        assertTrue(error.getMessage().contains("line 2"), error.getMessage());
    }

    @Test
    void rejectsUnknownSecurityMode() throws Exception {
        Path file = dir.resolve("smtp.properties");
        Files.writeString(file, "smtp.host=h\nsmtp.from=a@example.com\nsmtp.security=tls9\n");
        assertThrows(IllegalStateException.class, () -> SmtpSettings.load(Map.of(), file));
    }
}
