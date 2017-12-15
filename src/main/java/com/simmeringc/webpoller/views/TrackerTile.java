package com.simmeringc.webpoller.views;

import static com.simmeringc.webpoller.util.Text.abbreviate;

import com.simmeringc.webpoller.controllers.EmailAlerter;
import com.simmeringc.webpoller.controllers.PageFetcher;
import com.simmeringc.webpoller.controllers.PollListener;
import com.simmeringc.webpoller.controllers.WebPoller;
import com.simmeringc.webpoller.structs.ChangeEvent;
import com.simmeringc.webpoller.views.InputVerifier.TrackerRequest;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.net.URI;
import java.net.URL;
import java.time.Clock;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * One tracked page on a fixed-size gray tile: URL, email, threshold and interval on the left, and
 * Terminate, the email alert checkbox, the Diff percentage and the polling spinner on the right.
 */
public final class TrackerTile extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String GREEN = "#3CB371";
    private static final String RED = "#CC1100";

    private final int id;
    private final transient TrackerRequest request;
    private final JButton diffButton = new JButton();
    private final JCheckBox enableEmailAlerts = new JCheckBox("Enable Email Alerts");

    private transient WebPoller poller;
    private transient ScheduledExecutorService executor;
    private transient Consumer<TrackerTile> onTerminate;

    private TrackerTile(int id, TrackerRequest request) {
        this.id = id;
        this.request = request;
        buildLayout();
    }

    /**
     * Builds the tile and starts polling {@code request.intervalSeconds()} after the baseline fetch.
     *
     * @param alertsOn whether email alerts start switched on, when they can be sent at all
     */
    public static TrackerTile start(int id, TrackerRequest request, String baselineHtml, PageFetcher fetcher,
                                    EmailAlerter alerter, boolean alertsOn, Consumer<TrackerTile> onTerminate) {
        TrackerTile tile = new TrackerTile(id, request);
        tile.onTerminate = onTerminate;
        tile.poller = new WebPoller(request.url(), request.email(), baselineHtml, request.thresholdPercent(),
                fetcher, alerter, tile.new Listener(), Clock.systemDefaultZone());
        tile.configureAlerts(alertsOn);
        tile.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "webpoller-tracker-" + id);
            thread.setDaemon(true);
            return thread;
        });
        tile.executor.scheduleWithFixedDelay(tile.poller, request.intervalSeconds(), request.intervalSeconds(),
                TimeUnit.SECONDS);
        return tile;
    }

    private void buildLayout() {
        setLayout(new GridBagLayout());
        setPreferredSize(new Dimension(760, 90));
        setMaximumSize(new Dimension(760, 90));
        setMinimumSize(new Dimension(760, 90));
        setBorder(BorderFactory.createEtchedBorder());
        setBackground(Color.LIGHT_GRAY);

        String url = request.url();
        String email = request.email().isEmpty() ? "none" : request.email();
        String threshold = formatPercent(request.thresholdPercent());
        String interval = String.valueOf(request.intervalSeconds());

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weighty = 0.1;
        c.weightx = 0.5;

        JButton urlButton = plainButton("<HTML>URL: <FONT color=\"#000099\"><U>" + escape(abbreviate(url, 40))
                + "</U></FONT></HTML>");
        urlButton.setToolTipText(url);
        urlButton.addActionListener(event -> openInBrowser());
        c.gridx = 0;
        c.gridy = 0;
        add(urlButton, c);

        JButton emailButton = plainButton("<HTML>Email: <FONT color=\"#000099\"><U>" + escape(abbreviate(email, 40))
                + "</U></FONT></HTML>");
        emailButton.setToolTipText(email);
        emailButton.addActionListener(event -> openMailClient());
        c.gridx = 0;
        c.gridy = 1;
        add(emailButton, c);

        JButton thresholdText = plainButton("<HTML>Threshold: <U>" + abbreviate(threshold, 5) + "%</U></HTML>");
        thresholdText.setToolTipText(threshold + " percent");
        c.gridx = 0;
        c.gridy = 2;
        add(thresholdText, c);

        JButton intervalText = plainButton("<HTML>Interval: <U>" + abbreviate(interval, 5) + "s</U></HTML>");
        intervalText.setToolTipText(interval + " seconds");
        c.gridx = 0;
        c.gridy = 3;
        add(intervalText, c);

        setDiff(0.0);
        diffButton.addActionListener(event -> openDiff());
        c.gridx = 2;
        c.gridy = 3;
        add(diffButton, c);

        JButton terminateButton = new JButton("Terminate");
        terminateButton.setToolTipText("end this tracker");
        terminateButton.addActionListener(event -> terminate());
        c.gridx = 3;
        c.gridy = 0;
        c.weightx = 0.1;
        c.anchor = GridBagConstraints.FIRST_LINE_END;
        add(terminateButton, c);

        enableEmailAlerts.setSelected(true);
        enableEmailAlerts.setToolTipText("check to enable email alerts");
        enableEmailAlerts.addActionListener(event -> poller.setAlertsEnabled(enableEmailAlerts.isSelected()));
        c.gridx = 1;
        c.gridy = 3;
        add(enableEmailAlerts, c);

        c.weightx = 0.0;
        c.gridx = 3;
        c.gridy = 3;
        add(new JLabel("Polling...", spinner(), SwingConstants.CENTER), c);
    }

    private static JButton plainButton(String html) {
        JButton button = new JButton(html);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBorderPainted(false);
        button.setOpaque(false);
        button.setBackground(Color.WHITE);
        return button;
    }

    private static ImageIcon spinner() {
        URL image = TrackerTile.class.getResource("/animations/spinner.gif");
        return image == null ? new ImageIcon() : new ImageIcon(image);
    }

    private void configureAlerts(boolean alertsOn) {
        boolean canEmail = poller.canEmail();
        boolean enabled = canEmail && alertsOn;
        enableEmailAlerts.setSelected(enabled);
        enableEmailAlerts.setEnabled(canEmail);
        poller.setAlertsEnabled(enabled);
        if (!canEmail) {
            enableEmailAlerts.setToolTipText(request.email().isEmpty() ? "no email address was entered"
                    : "email alerts are off until SMTP settings are set (see the README)");
        }
    }

    /** Shows the current difference, red when it has reached the threshold and green otherwise. */
    private void setDiff(double percent) {
        String color = percent >= request.thresholdPercent() ? RED : GREEN;
        double shown = Math.round(percent * 100) / 100.0;
        diffButton.setText("<HTML>Diff: <FONT color=\"" + color + "\" size=14px><U>" + shown + "%</U></FONT></HTML>");
        diffButton.setToolTipText(shown + "% diff, click to view");
    }

    static String formatPercent(double value) {
        return String.format(Locale.ROOT, "%.2f", value).replaceAll("\\.?0+$", "");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public int id() {
        return id;
    }

    /** Short description for the Show threads menu item. */
    public String threadSummary() {
        String state = executor.isShutdown() ? "stopped" : "running";
        return String.format(Locale.ROOT, "Tracker %d: %s every %d s on thread webpoller-tracker-%d (%s)",
                id, abbreviate(request.url(), 40), request.intervalSeconds(), id, state);
    }

    private void openInBrowser() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(request.url()));
                SystemLog.log("Opening link in browser.");
                return;
            }
        } catch (Exception ex) {
            SystemLog.log("Failed to open link: " + ex.getMessage());
            return;
        }
        SystemLog.log("Failed to open link: not supported on this desktop.");
    }

    private void openMailClient() {
        if (request.email().isEmpty()) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MAIL)) {
                Desktop.getDesktop().mail(new URI("mailto:" + request.email()));
                SystemLog.log("Opening mail client.");
                return;
            }
        } catch (Exception ex) {
            SystemLog.log("Failed to open link: " + ex.getMessage());
            return;
        }
        SystemLog.log("Failed to open link: not supported on this desktop.");
    }

    /** Opens the Diff window: the last change if it is still the latest page, else baseline against latest. */
    private void openDiff() {
        SystemLog.log("Creating " + abbreviate(request.url(), 40) + " diff.");
        WebPoller.Snapshot now = poller.snapshot();
        ChangeEvent change = now.lastChange();
        diffButton.setEnabled(false);
        diffButton.setText("<HTML>Diff: <FONT color=\"#666666\">loading...</FONT></HTML>");
        Runnable restore = () -> {
            diffButton.setEnabled(true);
            setDiff(poller.differencePercent());
        };
        if (change != null && now.latestHtml().equals(change.afterHtml())) {
            DiffPane.show(request.url(), change.beforeHtml(), change.afterHtml(),
                    "Change detected at " + change.detectedAt().toLocalTime().withNano(0) + " ("
                            + formatPercent(change.changePercent()) + "%)", restore);
        } else {
            DiffPane.show(request.url(), now.baselineHtml(), now.latestHtml(),
                    (change == null ? "Since tracking started (" : "Since the last detected change (")
                            + formatPercent(now.differencePercent()) + "% different)", restore);
        }
    }

    /** Stops this tracker's thread and removes the tile. */
    public void terminate() {
        poller.stop();
        executor.shutdownNow();
        SystemLog.log("Tracker for " + abbreviate(request.url(), 40) + " terminated.");
        if (onTerminate != null) {
            onTerminate.accept(this);
        }
    }

    /** Receives poller events on the poller thread and updates the tile on the Swing thread. */
    private final class Listener implements PollListener {

        @Override
        public void polled(WebPoller source, double differencePercent) {
            SwingUtilities.invokeLater(() -> setDiff(differencePercent));
        }

        @Override
        public void fetchFailed(WebPoller source, String reason) {
            SystemLog.log("HTML get() failed at " + abbreviate(request.url(), 40) + " (" + reason
                    + "), trying again next poll.");
        }

        @Override
        public void pollFailed(WebPoller source, String reason) {
            SystemLog.log("Unexpected error at " + abbreviate(request.url(), 40) + " (" + reason
                    + "), trying again next poll.");
        }

        @Override
        public void changeDetected(WebPoller source, ChangeEvent change) {
            SystemLog.log(String.format(Locale.ROOT, "%.2f%% diff detected at: %s", change.changePercent(),
                    abbreviate(request.url(), 40)));
        }

        @Override
        public void alertSent(WebPoller source, String recipient) {
            SystemLog.log("Email sent to " + abbreviate(recipient, 40));
        }

        @Override
        public void alertFailed(WebPoller source, String recipient, String reason) {
            SystemLog.log("Email to " + abbreviate(recipient, 40) + " FAILED to send: " + reason);
        }
    }
}
