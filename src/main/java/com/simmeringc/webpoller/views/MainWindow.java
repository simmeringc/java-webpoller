package com.simmeringc.webpoller.views;

import com.simmeringc.webpoller.controllers.EmailAlerter;
import com.simmeringc.webpoller.controllers.SmtpSettings;
import com.simmeringc.webpoller.controllers.WebRequester;
import com.simmeringc.webpoller.views.InputVerifier.InvalidInputException;
import com.simmeringc.webpoller.views.InputVerifier.TrackerRequest;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;

/** The main window: tracked pages on top, the log in the middle and the input form at the bottom. */
public final class MainWindow {

    static final String APP_NAME = "Java WebPoller";

    /** Busy software-engineering pages that change often, for trying the app. */
    static final String[] DEMO_PAGES = {
        "https://news.ycombinator.com/newest",
        "https://news.ycombinator.com/active",
        "https://stackoverflow.com/?tab=hot",
        "https://stackoverflow.com/?tab=newest",
        "https://github.com/trending",
    };

    /** The form values the Sample sites menu fills in. The address never delivers, so alerts start off. */
    static final String SAMPLE_EMAIL = "you@example.com";
    static final String SAMPLE_THRESHOLD = "5";
    static final String SAMPLE_INTERVAL = "30";

    private final List<TrackerTile> tiles = new ArrayList<>();
    private final Map<TrackerTile, JSeparator> separators = new HashMap<>();
    private int nextTrackerId = 1;
    private EmailAlerter alerter;

    private JFrame frame;
    private JPanel trackerPanel;
    private TitledBorder trackerBorder;
    private JTextField urlForm;
    private JTextField emailForm;
    private JTextField thresholdForm;
    private JTextField intervalForm;
    private JButton enterButton;

    public static void main(String[] args) {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", APP_NAME);
        SwingUtilities.invokeLater(() -> new MainWindow().buildGUI());
    }

    void buildGUI() {
        frame = new JFrame(APP_NAME);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setSize(809, 601);
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
        frame.setJMenuBar(buildMenuBar());

        trackerPanel = new JPanel();
        trackerPanel.setLayout(new BoxLayout(trackerPanel, BoxLayout.Y_AXIS));
        trackerBorder = BorderFactory.createTitledBorder(BorderFactory.createEtchedBorder(Color.GRAY, Color.GRAY),
                "Tracking 0 websites");
        trackerPanel.setBorder(trackerBorder);
        JScrollPane trackerScroll = new JScrollPane(trackerPanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        trackerScroll.getVerticalScrollBar().setUnitIncrement(16);
        trackerScroll.setPreferredSize(new Dimension(500, 400));

        JPanel logPanel = new JPanel(new FlowLayout());
        logPanel.add(new JScrollPane(SystemLog.textArea()));

        frame.getContentPane().add(trackerScroll, BorderLayout.NORTH);
        frame.getContentPane().add(logPanel, BorderLayout.CENTER);
        frame.getContentPane().add(buildInputPanel(), BorderLayout.SOUTH);

        SystemLog.help();
        loadSmtpSettings();

        frame.setVisible(true);
        urlForm.requestFocusInWindow();
    }

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu debug = new JMenu("Debug");
        JMenu sampleSites = new JMenu("Sample sites");
        for (String url : DEMO_PAGES) {
            JMenuItem item = new JMenuItem(url);
            item.addActionListener(event -> fillDemo(url));
            sampleSites.add(item);
        }
        JMenuItem showThreads = new JMenuItem("Show threads");
        showThreads.addActionListener(event -> showThreads());
        debug.add(sampleSites);
        debug.add(showThreads);
        menuBar.add(debug);
        return menuBar;
    }

    private JPanel buildInputPanel() {
        urlForm = new JTextField(12);
        emailForm = new JTextField(12);
        thresholdForm = new JTextField(2);
        intervalForm = new JTextField(2);
        enterButton = new JButton("Enter");
        enterButton.addActionListener(event -> addTracker());
        JButton helpButton = new JButton("Help");
        helpButton.addActionListener(event -> SystemLog.help());
        for (JTextField field : List.of(urlForm, emailForm, thresholdForm, intervalForm)) {
            field.addActionListener(event -> enterButton.doClick());
        }
        emailForm.setToolTipText("Optional. Where alerts go; needs SMTP settings.");

        JPanel panel = new JPanel(new FlowLayout());
        panel.add(new JLabel("URL:"));
        panel.add(urlForm);
        panel.add(new JLabel("Email:"));
        panel.add(emailForm);
        panel.add(new JLabel("Threshold (%):"));
        panel.add(thresholdForm);
        panel.add(new JLabel("Interval (s):"));
        panel.add(intervalForm);
        panel.add(enterButton);
        panel.add(helpButton);
        frame.getRootPane().setDefaultButton(enterButton);
        return panel;
    }

    private void loadSmtpSettings() {
        try {
            alerter = SmtpSettings.load().map(EmailAlerter::new).orElse(null);
            SystemLog.log(alerter == null
                    ? "Email alerts are off: no SMTP settings found. See the README to set them up."
                    : "Email alerts are on: " + alerter.settings().describe() + ".");
        } catch (IllegalStateException ex) {
            alerter = null;
            SystemLog.log("Email alerts are off: SMTP settings error: " + ex.getMessage());
        }
    }

    private void fillDemo(String url) {
        urlForm.setText(url);
        emailForm.setText(SAMPLE_EMAIL);
        thresholdForm.setText(SAMPLE_THRESHOLD);
        intervalForm.setText(SAMPLE_INTERVAL);
    }

    private void showThreads() {
        if (tiles.isEmpty()) {
            SystemLog.log("No trackers are running.");
        }
        for (TrackerTile tile : tiles) {
            SystemLog.log(tile.threadSummary());
        }
    }

    /** Validates the form, fetches the baseline off the Swing thread, then starts a tracker. */
    private void addTracker() {
        TrackerRequest request;
        try {
            request = InputVerifier.verifyInput(urlForm.getText(), emailForm.getText(), thresholdForm.getText(),
                    intervalForm.getText());
        } catch (InvalidInputException ex) {
            SystemLog.log(ex.getMessage());
            return;
        }
        enterButton.setEnabled(false);
        SystemLog.log("Fetching " + request.url() + " ...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return WebRequester.fetch(request.url());
            }

            @Override
            protected void done() {
                enterButton.setEnabled(true);
                try {
                    startTracker(request, get());
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    SystemLog.log("Could not fetch " + request.url() + ": " + cause.getMessage());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void startTracker(TrackerRequest request, String baselineHtml) {
        boolean alertsOn = !SAMPLE_EMAIL.equalsIgnoreCase(request.email());
        TrackerTile tile = TrackerTile.start(nextTrackerId++, request, baselineHtml, WebRequester::fetch, alerter,
                alertsOn, this::removeTracker);
        tiles.add(tile);
        trackerPanel.add(tile);
        JSeparator separator = new JSeparator(SwingConstants.HORIZONTAL);
        separator.setMaximumSize(new Dimension(5, 5));
        trackerPanel.add(separator);
        separators.put(tile, separator);
        updateTrackerCount();
        SystemLog.log("Tracker " + tile.id() + " started: polling " + request.url() + " every "
                + request.intervalSeconds() + " s.");
        if (!request.email().isEmpty() && alerter == null) {
            SystemLog.log("Tracker " + tile.id() + " will not send email: SMTP settings are missing.");
        }
    }

    private void removeTracker(TrackerTile tile) {
        tiles.remove(tile);
        trackerPanel.remove(tile);
        trackerPanel.remove(separators.remove(tile));
        updateTrackerCount();
    }

    private void updateTrackerCount() {
        int count = tiles.size();
        trackerBorder.setTitle("Tracking " + count + (count == 1 ? " website" : " websites"));
        trackerPanel.revalidate();
        trackerPanel.repaint();
    }
}
