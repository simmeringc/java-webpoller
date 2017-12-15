package com.simmeringc.webpoller.views;

import com.simmeringc.webpoller.controllers.PageText;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import org.bitbucket.cowwoc.diffmatchpatch.DiffMatchPatch;
import org.bitbucket.cowwoc.diffmatchpatch.DiffMatchPatch.Diff;

/** A window that shows what changed in a page's visible text, with additions and removals marked. */
public final class DiffPane extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final Pattern LINE = Pattern.compile("[^\\n]*\\n|[^\\n]+$");
    private static final Pattern WORD = Pattern.compile("\\n|[^\\S\\n]+|[^\\s]+");
    static final String FIRST_CHANGE = "first-change";
    static final String ADDED_STYLE = "background-color:#d7f5dd; color:#0b5d1e";
    static final String REMOVED_STYLE = "background-color:#fbdada; color:#8a1c1c; text-decoration:line-through";

    private DiffPane(String url, String subtitle, String html, String summary) {
        super(MainWindow.APP_NAME + " Diff: " + url);

        JPanel header = new JPanel();
        header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.Y_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(10, 12, 8, 12));
        JLabel urlLabel = new JLabel(url);
        urlLabel.setFont(urlLabel.getFont().deriveFont(Font.BOLD));
        header.add(urlLabel);
        header.add(new JLabel(subtitle + ". " + summary));
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        legend.add(swatch("Added", new Color(0xd7f5dd), new Color(0x0b5d1e)));
        legend.add(javax.swing.Box.createHorizontalStrut(8));
        legend.add(swatch("Removed", new Color(0xfbdada), new Color(0x8a1c1c)));
        legend.setAlignmentX(LEFT_ALIGNMENT);
        urlLabel.setAlignmentX(LEFT_ALIGNMENT);
        header.add(legend);

        JEditorPane editorPane = new JEditorPane("text/html", html);
        editorPane.setEditable(false);
        editorPane.setCaretPosition(0);
        SwingUtilities.invokeLater(() -> editorPane.scrollToReference(FIRST_CHANGE));
        JScrollPane scroll = new JScrollPane(editorPane);
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Color.GRAY));

        add(header, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        setSize(760, 620);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    }

    private static JLabel swatch(String text, Color background, Color foreground) {
        JLabel label = new JLabel(" " + text + " ");
        label.setOpaque(true);
        label.setBackground(background);
        label.setForeground(foreground);
        label.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
        return label;
    }

    /** A finished comparison, ready to show. Built off the Swing thread. */
    record Prepared(String html, String summary) {
    }

    /** Extracts the visible text of both pages and diffs it. Slow on big pages, so not for the Swing thread. */
    static Prepared prepare(String beforeHtml, String afterHtml) {
        LinkedList<Diff> diffs = diff(PageText.extract(beforeHtml), PageText.extract(afterHtml));
        return new Prepared(toHtml(diffs), summary(diffs));
    }

    /**
     * Opens a diff window comparing the visible text of two versions of a page. Call it on the Swing
     * thread. The comparison runs in the background, and {@code whenDone} runs on the Swing thread
     * once the window is open or has failed, so the caller can drop its loading state.
     */
    public static void show(String url, String beforeHtml, String afterHtml, String subtitle, Runnable whenDone) {
        new SwingWorker<Prepared, Void>() {
            @Override
            protected Prepared doInBackground() {
                return prepare(beforeHtml, afterHtml);
            }

            @Override
            protected void done() {
                try {
                    Prepared prepared = get();
                    DiffPane pane = new DiffPane(url, subtitle, prepared.html(), prepared.summary());
                    pane.setLocationByPlatform(true);
                    pane.setVisible(true);
                } catch (ExecutionException | RuntimeException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    SystemLog.log("Could not create the diff: " + cause);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    whenDone.run();
                }
            }
        }.execute();
    }

    /**
     * Line-by-line diff that marks whole words: lines are matched first, and a changed line is
     * then compared word by word with the line it replaced.
     */
    static LinkedList<Diff> diff(String before, String after) {
        LinkedList<Diff> lines = tokenDiff(before, after, LINE);
        LinkedList<Diff> result = new LinkedList<>();
        for (int i = 0; i < lines.size(); i++) {
            Diff current = lines.get(i);
            Diff next = i + 1 < lines.size() ? lines.get(i + 1) : null;
            if (current.operation == DiffMatchPatch.Operation.DELETE && next != null
                    && next.operation == DiffMatchPatch.Operation.INSERT) {
                String[] removed = current.text.split("(?<=\\n)");
                String[] added = next.text.split("(?<=\\n)");
                int paired = Math.min(removed.length, added.length);
                for (int line = 0; line < paired; line++) {
                    result.addAll(tokenDiff(removed[line], added[line], WORD));
                }
                if (removed.length > paired) {
                    result.add(new Diff(DiffMatchPatch.Operation.DELETE, join(removed, paired)));
                }
                if (added.length > paired) {
                    result.add(new Diff(DiffMatchPatch.Operation.INSERT, join(added, paired)));
                }
                i++;
            } else {
                result.add(current);
            }
        }
        return result;
    }

    private static String join(String[] parts, int from) {
        return String.join("", java.util.Arrays.copyOfRange(parts, from, parts.length));
    }

    /** Diffs whole tokens (lines or words) by mapping each distinct token to one character. */
    private static LinkedList<Diff> tokenDiff(String before, String after, Pattern pattern) {
        List<String> tokens = new ArrayList<>();
        Map<String, Character> codes = new HashMap<>();
        String encodedBefore = encode(before, pattern, tokens, codes);
        String encodedAfter = encode(after, pattern, tokens, codes);
        DiffMatchPatch dmp = new DiffMatchPatch();
        if (encodedBefore == null || encodedAfter == null) {
            LinkedList<Diff> diffs = dmp.diffMain(before, after, true);
            dmp.diffCleanupSemantic(diffs);
            return diffs;
        }
        LinkedList<Diff> diffs = dmp.diffMain(encodedBefore, encodedAfter, false);
        if (pattern == WORD) {
            dmp.diffCleanupSemantic(diffs);
        }
        for (Diff diff : diffs) {
            StringBuilder text = new StringBuilder();
            for (char code : diff.text.toCharArray()) {
                text.append(tokens.get(code));
            }
            diff.text = text.toString();
        }
        return diffs;
    }

    /**
     * Maps each token to one character so the diff works on whole tokens.
     * Returns null when a page has more distinct words than fit, and the caller diffs characters.
     */
    private static String encode(String text, Pattern pattern, List<String> tokens, Map<String, Character> codes) {
        StringBuilder encoded = new StringBuilder();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String token = matcher.group();
            Character code = codes.get(token);
            if (code == null) {
                if (tokens.size() == Character.MAX_VALUE) {
                    return null;
                }
                code = (char) tokens.size();
                tokens.add(token);
                codes.put(token, code);
            }
            encoded.append(code.charValue());
        }
        return encoded.toString();
    }

    static String summary(LinkedList<Diff> diffs) {
        int added = 0;
        int removed = 0;
        for (Diff diff : diffs) {
            if (diff.operation == DiffMatchPatch.Operation.INSERT) {
                added += words(diff.text);
            } else if (diff.operation == DiffMatchPatch.Operation.DELETE) {
                removed += words(diff.text);
            }
        }
        if (added == 0 && removed == 0) {
            return "No text changes.";
        }
        return added + (added == 1 ? " word" : " words") + " added, " + removed + " removed.";
    }

    private static int words(String text) {
        String trimmed = text.strip();
        return trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
    }

    static String toHtml(LinkedList<Diff> diffs) {
        StringBuilder html = new StringBuilder("<html><body style=\"font-family:sans-serif; padding:8px\">");
        DiffMatchPatch.Operation previous = null;
        boolean anchored = false;
        for (Diff diff : diffs) {
            String text = escape(diff.text);
            if (!anchored && diff.operation != DiffMatchPatch.Operation.EQUAL) {
                html.append("<a name=\"").append(FIRST_CHANGE).append("\"></a>");
                anchored = true;
            }
            if (previous == DiffMatchPatch.Operation.DELETE && diff.operation == DiffMatchPatch.Operation.INSERT
                    && !diff.text.startsWith("\n")) {
                html.append(' ');
            }
            previous = diff.operation;
            switch (diff.operation) {
                case INSERT -> html.append("<span style=\"").append(ADDED_STYLE).append("\">").append(text)
                        .append("</span>");
                case DELETE -> html.append("<span style=\"").append(REMOVED_STYLE).append("\">").append(text)
                        .append("</span>");
                default -> html.append(text);
            }
        }
        return html.append("</body></html>").toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}
