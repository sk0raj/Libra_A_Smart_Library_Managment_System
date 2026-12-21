package com.libra.service;

import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.BorrowRequest;
import com.libra.model.Fine;
import com.libra.model.Loan;
import com.libra.model.Notification;
import com.libra.model.Payment;
import com.libra.model.Reservation;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.LibraryClock;
import java.nio.file.Path;

/** Creates and wires every repository and service once (simple dependency injection by hand). */
public class LibraryContext {
    public final LibraryClock clock = new LibraryClock();
    public final Path dataDir;

    public final Repository<User> userRepo;
    public final Repository<Book> bookRepo;
    public final Repository<BookCopy> copyRepo;
    public final Repository<BorrowRequest> requestRepo;
    public final Repository<Loan> loanRepo;
    public final Repository<Fine> fineRepo;
    public final Repository<Payment> paymentRepo;
    public final Repository<Reservation> reservationRepo;
    public final Repository<Notification> notificationRepo;

    public final AuditLog audit;
    public final AuthService auth;
    public final CatalogService catalog;
    public final NotificationService notifier;
    public final FineService fineService;
    public final CirculationService circulation;
    public final RecommendationService recommender;
    public final ReportService reports;
    public final BackupService backup;

    public LibraryContext(Path dataDir) {
        this.dataDir = dataDir;
        userRepo = new Repository<>(dataDir, "users");
        bookRepo = new Repository<>(dataDir, "books");
        copyRepo = new Repository<>(dataDir, "copies");
        requestRepo = new Repository<>(dataDir, "requests");
        loanRepo = new Repository<>(dataDir, "loans");
        fineRepo = new Repository<>(dataDir, "fines");
        paymentRepo = new Repository<>(dataDir, "payments");
        reservationRepo = new Repository<>(dataDir, "reservations");
        notificationRepo = new Repository<>(dataDir, "notifications");

        audit = new AuditLog(dataDir.resolve("audit.log"), clock);
        auth = new AuthService(userRepo, clock, audit);
        catalog = new CatalogService(bookRepo, copyRepo, loanRepo, audit);
        notifier = new NotificationService(notificationRepo, loanRepo, bookRepo, clock);
        fineService = new FineService(fineRepo, paymentRepo, notifier, audit, clock);
        circulation = new CirculationService(userRepo, bookRepo, copyRepo, requestRepo, loanRepo, reservationRepo,
                fineService, notifier, audit, clock);
        recommender = new RecommendationService(bookRepo, copyRepo, loanRepo);
        reports = new ReportService(bookRepo, copyRepo, loanRepo, userRepo, auth, circulation, fineService, clock, audit);
        backup = new BackupService(dataDir, dataDir.resolveSibling("backups"), audit);
    }
}
