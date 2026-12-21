package com.libra.ui;

import java.util.List;
import java.util.Scanner;

/** Keyboard input and table output helpers for the text interface. */
public class Console {
    private final Scanner in = new Scanner(System.in);
    /** Run with -Dlibra.echo=true when input is piped from a script, so a recorded session shows what was typed. */
    private static final boolean ECHO = Boolean.getBoolean("libra.echo");

    public String ask(String prompt) {
        System.out.print(prompt + ": ");
        String line = in.hasNextLine() ? in.nextLine().trim() : "";
        if (ECHO) System.out.println(line);
        return line;
    }

    /** Re-asks until the user types a whole number inside [min, max]. */
    public int askInt(String prompt, int min, int max) {
        while (true) {
            String s = ask(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) { }
            System.out.println("  Please enter a number between " + min + " and " + max + ".");
        }
    }

    public double askMoney(String prompt) {
        while (true) {
            String s = ask(prompt);
            try {
                double v = Double.parseDouble(s);
                if (v > 0) return v;
            } catch (NumberFormatException ignored) { }
            System.out.println("  Please enter a positive amount.");
        }
    }

    public boolean confirm(String prompt) { return ask(prompt + " (y/N)").equalsIgnoreCase("y"); }

    public String askPassword(String prompt) {
        java.io.Console c = System.console();
        if (c != null) return new String(c.readPassword(prompt + ": "));
        return ask(prompt);
    }

    public void title(String text) {
        String line = "=".repeat(64);
        System.out.println("\n" + line + "\n  " + text.toUpperCase() + "\n" + line);
    }

    public void menu(String title, String... options) {
        System.out.println("\n--- " + title + " ---");
        for (String o : options) System.out.println("  " + o);
    }

    public void ok(String msg) { System.out.println("[OK] " + msg); }
    public void warn(String msg) { System.out.println("[!] " + msg); }

    /** Prints a boxed table; long cells are shortened so rows stay on one line. */
    public void table(List<String> header, List<List<String>> rows) {
        if (rows.isEmpty()) {
            System.out.println("  (no records)");
            return;
        }
        int[] w = new int[header.size()];
        for (int i = 0; i < w.length; i++) w[i] = header.get(i).length();
        List<List<String>> cut = rows.stream().map(r -> r.stream().map(c -> shorten(c, 34)).toList()).toList();
        for (List<String> r : cut) for (int i = 0; i < w.length; i++) w[i] = Math.max(w[i], r.get(i).length());
        String sep = separator(w);
        System.out.println(sep);
        System.out.println(row(header, w));
        System.out.println(sep);
        for (List<String> r : cut) System.out.println(row(r, w));
        System.out.println(sep);
        System.out.println(rows.size() + " record(s)");
    }

    private static String shorten(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 3) + "..."; }

    private static String separator(int[] w) {
        StringBuilder sb = new StringBuilder("+");
        for (int x : w) sb.append("-".repeat(x + 2)).append("+");
        return sb.toString();
    }

    private static String row(List<String> cells, int[] w) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < w.length; i++) sb.append(" ").append(String.format("%-" + w[i] + "s", cells.get(i))).append(" |");
        return sb.toString();
    }
}
