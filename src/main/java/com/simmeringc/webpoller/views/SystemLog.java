package com.simmeringc.webpoller.views;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;

/** The log at the bottom of the main window. Safe to call from any thread. */
public final class SystemLog {

    /** The log keeps this many lines and drops the oldest, so a long run cannot fill memory. */
    static final int MAX_LINES = 1000;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String[] HELP = {
        "1. Java WebPoller: get email alerts when the content on a webpage changes",
        "2. Enter a URL and an email to be alerted upon a webpage change.",
        "3. Set the change-threshold (percent) and poll-interval (seconds), then hit 'Enter'.",
        "4. If the threshold is set to 10, an alert is sent when 10% of the web page changes, etc.",
        "5. Java WebPoller keeps polling every interval and sending alerts until the app is closed.",
        "6. Pick a busy tech site from Debug > Sample sites to see it work.",
    };

    private static final JTextArea TEXT_AREA = createTextArea();

    private SystemLog() {
    }

    private static JTextArea createTextArea() {
        JTextArea area = new JTextArea(8, 66);
        area.setLineWrap(true);
        area.setText("System log:");
        ((DefaultCaret) area.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        return area;
    }

    public static JTextArea textArea() {
        return TEXT_AREA;
    }

    /** Appends one time-stamped line. */
    public static void log(String message) {
        append(LocalTime.now().format(TIME) + " - " + message);
    }

    /** Prints the short how-to shown at startup and by the Help button. */
    public static void help() {
        append("");
        for (String line : HELP) {
            append(line);
        }
    }

    /** Drops the oldest lines of {@code area} until at most {@code maxLines} remain. */
    static void trim(JTextArea area, int maxLines) {
        int extra = area.getLineCount() - maxLines;
        if (extra <= 0) {
            return;
        }
        try {
            area.replaceRange("", 0, area.getLineStartOffset(extra));
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void append(String line) {
        Runnable update = () -> {
            TEXT_AREA.append("\n" + line);
            trim(TEXT_AREA, MAX_LINES);
        };
        if (SwingUtilities.isEventDispatchThread()) {
            update.run();
        } else {
            SwingUtilities.invokeLater(update);
        }
    }
}
