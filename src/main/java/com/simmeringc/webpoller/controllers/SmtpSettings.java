package com.simmeringc.webpoller.controllers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Outgoing mail settings. Nothing is hardcoded: values come from a local properties file and
 * environment variables, and an environment variable always wins over the file.
 *
 * <p>The file is {@code ~/.config/java-webpoller/smtp.properties}, or the path in
 * {@code WEBPOLLER_CONFIG}, which must exist. It holds {@code key=value} lines, and values are taken
 * literally with no escaping. See {@code config/smtp.properties.example}.
 */
public record SmtpSettings(String host, int port, String username, String password, String from,
                           Security security, String source) {

    /** How the connection to the SMTP server is secured. */
    public enum Security {
        /** Plain connection upgraded with STARTTLS (port 587). Required, never optional. */
        STARTTLS,
        /** TLS from the first byte (port 465). */
        SSL,
        /** No encryption. Only for a local test server. */
        NONE
    }

    static final String CONFIG_ENV = "WEBPOLLER_CONFIG";

    /** Loads settings from the real environment and the default config file. */
    public static Optional<SmtpSettings> load() {
        return load(System.getenv(), defaultConfigFile());
    }

    static Path defaultConfigFile() {
        return Path.of(System.getProperty("user.home"), ".config", "java-webpoller", "smtp.properties");
    }

    /**
     * Loads settings from {@code env} and the properties file. Returns empty when no host is set,
     * which turns email alerts off.
     *
     * @throws IllegalStateException when the settings are present but wrong: an unreadable or missing
     *                               {@code WEBPOLLER_CONFIG} file, no sender, a bad security mode or a bad port
     */
    static Optional<SmtpSettings> load(Map<String, String> env, Path defaultFile) {
        String configured = env.get(CONFIG_ENV);
        boolean explicit = configured != null && !configured.isBlank();
        Path file = explicit ? Path.of(configured.strip()) : defaultFile;
        Map<String, String> props = Map.of();
        boolean fromFile = false;
        if (Files.isRegularFile(file)) {
            props = readFile(file);
            fromFile = true;
        } else if (explicit) {
            throw new IllegalStateException(CONFIG_ENV + " points to " + file + ", which is not a file");
        }
        String host = value(env, props, "host");
        if (host == null) {
            return Optional.empty();
        }
        String username = value(env, props, "username");
        String from = Optional.ofNullable(value(env, props, "from")).orElse(username);
        if (from == null) {
            throw new IllegalStateException("smtp.host is set but there is no sender: set smtp.from or smtp.username");
        }
        String securityText = Optional.ofNullable(value(env, props, "security")).orElse("starttls");
        Security security;
        try {
            security = Security.valueOf(securityText.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("smtp.security must be starttls, ssl or none, not \"" + securityText + "\"");
        }
        String portText = value(env, props, "port");
        int port = portText == null ? defaultPort(security) : parsePort(portText);
        String source = fromFile ? file.toString() : "environment";
        return Optional.of(new SmtpSettings(host.trim(), port, username, value(env, props, "password"),
                from.trim(), security, source));
    }

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text.trim());
            if (port >= 1 && port <= 65535) {
                return port;
            }
        } catch (NumberFormatException ex) {
            // reported below
        }
        throw new IllegalStateException("smtp.port must be a number from 1 to 65535, not \"" + text + "\"");
    }

    /**
     * Reads {@code key=value} lines. Values are taken literally, so a backslash in a password stays
     * a backslash. Blank lines and lines starting with {@code #} are skipped.
     */
    private static Map<String, String> readFile(Path file) {
        Map<String, String> props = new HashMap<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read " + file + ": " + ex.getMessage(), ex);
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int equals = line.indexOf('=');
            if (equals < 1) {
                throw new IllegalStateException(file + " line " + (i + 1) + " is not key=value");
            }
            props.put(line.substring(0, equals).strip(), line.substring(equals + 1).strip());
        }
        return props;
    }

    private static int defaultPort(Security security) {
        return switch (security) {
            case STARTTLS -> 587;
            case SSL -> 465;
            case NONE -> 25;
        };
    }

    /**
     * Reads {@code WEBPOLLER_SMTP_<KEY>} first, then {@code smtp.<key>} from the file. A blank
     * environment variable counts as unset, so it never hides a value from the file.
     */
    private static String value(Map<String, String> env, Map<String, String> props, String key) {
        String fromEnv = env.get("WEBPOLLER_SMTP_" + key.toUpperCase(Locale.ROOT));
        String raw = fromEnv != null && !fromEnv.isBlank() ? fromEnv : props.get("smtp." + key);
        return raw == null || raw.isBlank() ? null : raw;
    }

    /** True when a username is set, so the server expects a login. */
    public boolean authenticates() {
        return username != null;
    }

    /** Safe to show in the log: never includes the password. */
    public String describe() {
        return host + ":" + port + " (" + security.name().toLowerCase(Locale.ROOT) + ", from " + from
                + ", settings from " + source + ")";
    }

    @Override
    public String toString() {
        return "SmtpSettings[" + describe() + "]";
    }
}
