package com.libra.service;

import com.libra.model.User;
import com.libra.util.LibraryClock;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Append-only text log of important actions (who did what, and when). */
public class AuditLog {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Path file;
    private final LibraryClock clock;

    public AuditLog(Path file, LibraryClock clock) {
        this.file = file;
        this.clock = clock;
    }

    public synchronized void log(User actor, String action, String detail) {
        String who = actor == null ? "system" : actor.getUsername() + " (" + actor.getRole() + ")";
        String line = clock.now().format(FORMAT) + " | " + who + " | " + action + " | " + detail + System.lineSeparator();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Audit log could not be written: " + e.getMessage());
        }
    }

    public synchronized List<String> recent(int count) {
        try {
            if (!Files.exists(file)) return List.of();
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            return lines.subList(Math.max(0, lines.size() - count), lines.size());
        } catch (IOException e) {
            return List.of();
        }
    }
}
