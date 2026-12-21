package com.libra.ui;

import com.libra.exception.LibraryException;
import com.libra.model.Book;
import com.libra.model.Fine;
import com.libra.model.Loan;
import com.libra.service.LibraryContext;
import java.util.List;

/** Shared behaviour of the Admin and Student menus: error handling and common tables. */
abstract class BaseMenu {
    protected final LibraryContext ctx;
    protected final Console io;

    BaseMenu(LibraryContext ctx, Console io) {
        this.ctx = ctx;
        this.io = io;
    }

    /** Runs one menu action; business-rule errors are shown as messages instead of crashing the program. */
    protected void safely(Runnable action) {
        try {
            action.run();
        } catch (LibraryException e) {
            io.warn(e.getMessage());
        } catch (RuntimeException e) {
            io.warn("Unexpected error: " + e);
        }
    }

    protected void showBooks(List<Book> books) {
        io.table(List.of("ID", "Title", "Author", "Category", "Year", "Avail/Total"),
                books.stream().map(b -> List.of(String.valueOf(b.getId()), b.getTitle(), b.getAuthor(), b.getCategory(),
                        String.valueOf(b.getYear()), ctx.catalog.availableCopies(b.getId()) + "/" + ctx.catalog.totalCopies(b.getId()))).toList());
    }

    protected void showLoans(List<Loan> loans, boolean withStudent) {
        var today = ctx.clock.today();
        io.table(withStudent ? List.of("Loan", "Student", "Book", "Due", "Status", "Renewed")
                        : List.of("Loan", "Book", "Due", "Status", "Renewed"),
                loans.stream().map(l -> {
                    String status = l.isReturned() ? "Returned " + l.getReturnDate()
                            : l.isOverdue(today) ? l.daysLate(today) + " day(s) OVERDUE"
                            : java.time.temporal.ChronoUnit.DAYS.between(today, l.getDueDate()) + " day(s) left";
                    String book = ctx.reports.bookTitle(l.getBookId());
                    return withStudent
                            ? List.of(String.valueOf(l.getId()), ctx.reports.studentName(l.getStudentId()), book,
                                    l.getDueDate().toString(), status, l.getRenewals() + "x")
                            : List.of(String.valueOf(l.getId()), book, l.getDueDate().toString(), status, l.getRenewals() + "x");
                }).toList());
    }

    protected void showFines(List<Fine> fines) {
        io.table(List.of("Fine", "Student", "Days", "Amount", "Paid", "Status"),
                fines.stream().map(f -> List.of(String.valueOf(f.getId()), ctx.reports.studentName(f.getStudentId()),
                        String.valueOf(f.getDaysLate()), String.format("%.2f", f.getAmount()),
                        String.format("%.2f", f.getPaidAmount()), f.getStatus().name())).toList());
    }

    protected void searchCatalogue() {
        String keyword = io.ask("Search (title, author, ISBN or category; Enter = all)");
        boolean onlyAvailable = io.confirm("Show only available books?");
        showBooks(ctx.catalog.find(keyword, null, onlyAvailable));
    }

    protected void browseCategories() {
        List<String> cats = ctx.catalog.categories();
        for (int i = 0; i < cats.size(); i++) System.out.println("  " + (i + 1) + ". " + cats.get(i));
        int c = io.askInt("Choose category (0 = cancel)", 0, cats.size());
        if (c > 0) showBooks(ctx.catalog.find("", cats.get(c - 1), false));
    }

    protected void showNotifications(int userId) {
        var list = ctx.notifier.forUser(userId);
        io.table(List.of("When", "Message", "New"),
                list.stream().limit(15).map(n -> List.of(n.getCreatedAt().toLocalDate().toString(), n.getMessage(), n.isRead() ? "" : "*")).toList());
        ctx.notifier.markAllRead(userId);
    }
}
