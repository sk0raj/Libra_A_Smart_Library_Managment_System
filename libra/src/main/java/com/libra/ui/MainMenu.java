package com.libra.ui;

import com.libra.exception.LibraryException;
import com.libra.model.Role;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.service.LibraryContext;

/** Entry screen: sign in as administrator or student, or register a new student account. */
public class MainMenu {
    private final LibraryContext ctx;
    private final Console io = new Console();

    public MainMenu(LibraryContext ctx) { this.ctx = ctx; }

    public void run() {
        ctx.notifier.startBackgroundReminders(60);
        while (true) {
            io.title("Libra - University Library System");
            io.menu("Main menu", "1. Administrator login", "2. Student login", "3. Student registration", "0. Exit");
            int choice = io.askInt("Choose", 0, 3);
            try {
                switch (choice) {
                    case 0 -> {
                        ctx.notifier.stop();
                        System.out.println("Goodbye!");
                        return;
                    }
                    case 1 -> login(Role.ADMIN);
                    case 2 -> login(Role.STUDENT);
                    case 3 -> register();
                    default -> { }
                }
            } catch (LibraryException e) {
                io.warn(e.getMessage());
            }
        }
    }

    private void login(Role role) {
        String username = io.ask("Username");
        String password = io.askPassword("Password");
        User user = ctx.auth.login(username, password, role);
        if (user instanceof Student s) new StudentMenu(ctx, io, s).run();
        else new AdminMenu(ctx, io, user).run();
    }

    private void register() {
        Student s = ctx.auth.registerStudent(io.ask("Full name"), io.ask("Username"), io.ask("Email"),
                io.askPassword("Password (min 6 characters)"), io.ask("Department"));
        io.ok("Account created. Your student code is " + s.getStudentCode() + ". You can now log in.");
    }
}
