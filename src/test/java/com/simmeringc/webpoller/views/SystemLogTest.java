package com.simmeringc.webpoller.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.JTextArea;
import org.junit.jupiter.api.Test;

class SystemLogTest {

    @Test
    void trimKeepsTheNewestLines() {
        JTextArea area = new JTextArea();
        for (int i = 1; i <= 10; i++) {
            area.append(i == 1 ? "line " + i : "\nline " + i);
        }
        SystemLog.trim(area, 4);
        assertEquals(4, area.getLineCount());
        assertEquals("line 7\nline 8\nline 9\nline 10", area.getText());
    }

    @Test
    void trimLeavesAShortLogAlone() {
        JTextArea area = new JTextArea("a\nb");
        SystemLog.trim(area, 5);
        assertEquals("a\nb", area.getText());
    }

    @Test
    void theRealLogIsCapped() throws Exception {
        for (int i = 0; i < SystemLog.MAX_LINES + 50; i++) {
            SystemLog.log("entry " + i);
        }
        javax.swing.SwingUtilities.invokeAndWait(() -> { });
        String text = SystemLog.textArea().getText();
        assertTrue(SystemLog.textArea().getLineCount() <= SystemLog.MAX_LINES);
        assertTrue(text.contains("entry " + (SystemLog.MAX_LINES + 49)));
        assertFalse(text.contains("entry 0\n"));
    }
}
