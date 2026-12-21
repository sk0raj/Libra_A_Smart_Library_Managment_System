package com.libra.service;

import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.Notification;
import com.libra.repository.Repository;
import com.libra.util.LibraryClock;
import com.libra.util.LibraryConfig;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** In-app notifications plus a background thread that scans for due and overdue books. */
public class NotificationService {
    private final Repository<Notification> notifications;
    private final Repository<Loan> loans;
    private final Repository<Book> books;
    private final LibraryClock clock;
    private ScheduledExecutorService scheduler;

    public NotificationService(Repository<Notification> notifications, Repository<Loan> loans,
                               Repository<Book> books, LibraryClock clock) {
        this.notifications = notifications;
        this.loans = loans;
        this.books = books;
        this.clock = clock;
    }

    public synchronized void notifyUser(int userId, String message) {
        notifications.save(new Notification(notifications.nextId(), userId, message, clock.now()));
    }

    public List<Notification> forUser(int userId) {
        List<Notification> list = new ArrayList<>(notifications.find(n -> n.getUserId() == userId));
        Collections.reverse(list);
        return list;
    }

    public long unreadCount(int userId) {
        return notifications.find(n -> n.getUserId() == userId && !n.isRead()).size();
    }

    public synchronized void markAllRead(int userId) {
        notifications.find(n -> n.getUserId() == userId && !n.isRead()).forEach(n -> {
            n.markRead();
            notifications.save(n);
        });
    }

    /** Creates reminders for books due within REMINDER_DAYS and for overdue books. Never repeats a message on the same day. */
    public synchronized int runReminderScan() {
        LocalDate today = clock.today();
        int created = 0;
        for (Loan loan : loans.find(Loan::isActive)) {
            String title = books.findById(loan.getBookId()).map(Book::getTitle).orElse("a book");
            long daysLeft = ChronoUnit.DAYS.between(today, loan.getDueDate());
            String message = null;
            if (daysLeft < 0) {
                message = "OVERDUE: \"" + title + "\" is " + (-daysLeft) + " day(s) late. Fine so far: BDT "
                        + String.format("%.2f", -daysLeft * LibraryConfig.FINE_PER_DAY) + ".";
            } else if (daysLeft <= LibraryConfig.REMINDER_DAYS) {
                message = "Reminder: \"" + title + "\" is due on " + loan.getDueDate() + " (" + daysLeft + " day(s) left).";
            }
            if (message != null && !alreadySentToday(loan.getStudentId(), message, today)) {
                notifyUser(loan.getStudentId(), message);
                created++;
            }
        }
        return created;
    }

    private boolean alreadySentToday(int userId, String message, LocalDate today) {
        return !notifications.find(n -> n.getUserId() == userId && n.getMessage().equals(message)
                && n.getCreatedAt().toLocalDate().equals(today)).isEmpty();
    }

    /** Starts a daemon thread that repeats the reminder scan. */
    public synchronized void startBackgroundReminders(long periodSeconds) {
        if (scheduler != null) return;
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "reminder-thread");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(() -> {
            try { runReminderScan(); } catch (RuntimeException e) { System.err.println("Reminder scan failed: " + e.getMessage()); }
        }, 0, periodSeconds, TimeUnit.SECONDS);
    }

    public synchronized void stop() {
        if (scheduler != null) scheduler.shutdownNow();
        scheduler = null;
    }
}
