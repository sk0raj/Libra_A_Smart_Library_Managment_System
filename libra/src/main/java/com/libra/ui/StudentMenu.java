package com.libra.ui;

import com.libra.model.BorrowRequest;
import com.libra.model.Student;
import com.libra.service.LibraryContext;
import com.libra.service.RecommendationService.Recommendation;
import java.util.List;

/** Everything a student can do. Services check permissions again, so hiding a menu item is never the only protection. */
class StudentMenu extends BaseMenu {
    private final Student me;

    StudentMenu(LibraryContext ctx, Console io, Student me) {
        super(ctx, io);
        this.me = me;
    }

    void run() {
        ctx.notifier.runReminderScan();
        io.title("Student workspace - " + me.getFullName() + " (" + me.getStudentCode() + ")");
        while (true) {
            long unread = ctx.notifier.unreadCount(me.getId());
            io.menu("Student menu",
                    "1. Search catalogue", "2. Browse by category", "3. Request a book", "4. My requests",
                    "5. My issued books (renew)", "6. Reserve an unavailable book", "7. My fines",
                    "8. Recommended for me", "9. Notifications" + (unread > 0 ? "  (" + unread + " new)" : ""),
                    "10. Change password", "0. Log out");
            int choice = io.askInt("Choose", 0, 10);
            if (choice == 0) return;
            safely(() -> handle(choice));
        }
    }

    private void handle(int choice) {
        switch (choice) {
            case 1 -> searchCatalogue();
            case 2 -> browseCategories();
            case 3 -> {
                int id = io.askInt("Book ID to request", 1, Integer.MAX_VALUE);
                BorrowRequest r = ctx.circulation.requestBook(me, id);
                io.ok("Request #" + r.getId() + " sent. An administrator will review it.");
            }
            case 4 -> myRequests();
            case 5 -> myLoans();
            case 6 -> reservations();
            case 7 -> {
                showFines(ctx.fineService.forStudent(me.getId()));
                System.out.printf("Outstanding balance: BDT %.2f%n", ctx.fineService.outstandingFor(me.getId()));
            }
            case 8 -> {
                List<Recommendation> recs = ctx.recommender.recommend(me.getId(), 5);
                io.table(List.of("ID", "Title", "Author", "Score", "Why"),
                        recs.stream().map(r -> List.of(String.valueOf(r.book().getId()), r.book().getTitle(), r.book().getAuthor(),
                                String.format("%.1f", r.score()), r.reason())).toList());
            }
            case 9 -> showNotifications(me.getId());
            case 10 -> {
                ctx.auth.changePassword(me, io.askPassword("Current password"), io.askPassword("New password"));
                io.ok("Password changed.");
            }
            default -> { }
        }
    }

    private void myRequests() {
        var list = ctx.circulation.requestsOf(me.getId());
        io.table(List.of("Req", "Book", "Requested", "Status", "Remark"),
                list.stream().map(r -> List.of(String.valueOf(r.getId()), ctx.reports.bookTitle(r.getBookId()),
                        r.getRequestedAt().toLocalDate().toString(), r.getStatus().name(), r.getRemark())).toList());
        if (!ctx.circulation.pendingRequestsOf(me.getId()).isEmpty()) {
            int id = io.askInt("Request ID to cancel (0 = none)", 0, Integer.MAX_VALUE);
            if (id > 0) {
                ctx.circulation.cancelRequest(me, id);
                io.ok("Request cancelled.");
            }
        }
    }

    private void myLoans() {
        showLoans(ctx.circulation.historyOf(me.getId()), false);
        if (!ctx.circulation.activeLoansOf(me.getId()).isEmpty()) {
            int id = io.askInt("Loan ID to renew (0 = none)", 0, Integer.MAX_VALUE);
            if (id > 0) {
                var loan = ctx.circulation.renew(me, id);
                io.ok("Renewed. New due date: " + loan.getDueDate());
            }
        }
    }

    private void reservations() {
        var mine = ctx.circulation.reservationsOf(me.getId());
        io.table(List.of("Res", "Book", "Position"),
                mine.stream().map(r -> List.of(String.valueOf(r.getId()), ctx.reports.bookTitle(r.getBookId()),
                        String.valueOf(ctx.circulation.waitingFor(r.getBookId()).indexOf(r) + 1))).toList());
        int id = io.askInt("Book ID to reserve (0 = none)", 0, Integer.MAX_VALUE);
        if (id > 0) {
            ctx.circulation.reserve(me, id);
            io.ok("You are on the waiting list. We will notify you when a copy is returned.");
        }
    }
}
