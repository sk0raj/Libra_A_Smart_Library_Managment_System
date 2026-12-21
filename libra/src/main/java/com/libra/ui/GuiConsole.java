package com.libra.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Lets the console application run inside a window when the jar is double-clicked.
 * System.out is redirected to a text area and System.in is fed from a text field,
 * so the menus work exactly as they do in a terminal.
 */
public final class GuiConsole {
    private GuiConsole() { }

    public static void start(Runnable app) throws IOException {
        PipedOutputStream toApp = new PipedOutputStream();
        System.setIn(new PipedInputStream(toApp));

        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        area.setBackground(new Color(0x0F172A));
        area.setForeground(new Color(0xE5E7EB));
        area.setCaretColor(Color.WHITE);
        area.setBorder(new EmptyBorder(8, 8, 8, 8));

        JTextField field = new JTextField();
        field.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));

        JFrame frame = new JFrame("Libra - University Library System (type a choice and press Enter)");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.add(new JScrollPane(area), BorderLayout.CENTER);
        frame.add(field, BorderLayout.SOUTH);
        frame.setSize(1000, 680);
        frame.setLocationRelativeTo(null);

        field.addActionListener(e -> {
            String text = field.getText();
            field.setText("");
            append(area, text + "\n");
            try {
                toApp.write((text + "\n").getBytes(StandardCharsets.UTF_8));
                toApp.flush();
            } catch (IOException ignored) { }
        });

        PrintStream out = new PrintStream(new OutputStream() {
            @Override public void write(int b) { append(area, String.valueOf((char) b)); }
            @Override public void write(byte[] b, int off, int len) { append(area, new String(b, off, len, StandardCharsets.UTF_8)); }
        }, true, StandardCharsets.UTF_8);
        System.setOut(out);
        System.setErr(out);

        SwingUtilities.invokeLater(() -> {
            frame.setVisible(true);
            field.requestFocusInWindow();
        });
        Thread t = new Thread(() -> {
            try { app.run(); } finally { SwingUtilities.invokeLater(frame::dispose); System.exit(0); }
        }, "libra-app");
        t.start();
    }

    private static void append(JTextArea area, String s) {
        SwingUtilities.invokeLater(() -> {
            area.append(s);
            area.setCaretPosition(area.getDocument().getLength());
        });
    }
}
