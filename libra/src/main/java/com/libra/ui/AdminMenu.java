package com.libra.ui;

import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.CopyStatus;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.service.CirculationService.ReturnResult;
import com.libra.service.LibraryContext;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Administrator workspace, grouped into sub-menus so the main menu stays short. */
class AdminMenu extends BaseMenu {
    private final User admin;

    AdminMenu(LibraryContext ctx, Console io, User admin) {
        super(ctx, io);
        this.admin = admin;
    }

    void run() {
        io.title("Administrator workspace - " + admin.getFullName());
        dashboard();
        while (true) {
            io.menu("Administrator menu", "1. Dashboard", "2. Book catalogue", "3. Borrow requests", "4. Circulation (issue / return / loans)",
                    "5. Students", "6. Fines and payments", "7. Reports and export", "8. System tools", "0. Log out");
            int choice = io.askInt("Choose", 0, 8);
            if (choice == 0) return;
            switch (choice) {
                case 1 -> safely(this::dashboard);
                case 2 -> catalogue();
                case 3 -> requests();
                case 4 -> circulation();
                case 5 -> students();
                case 6 -> fines();
                case 7 -> reports();
                case 8 -> system();
                default -> { }
            }
        }
    }

    private void dashboard() {
        io.title("Library dashboard (" + ctx.clock.today() + ")");
        io.table(List.of("Measure", "Value"), ctx.reports.dashboard().entrySet().stream()
                .map(e -> List.of(e.getKey(), e.getValue())).toList());
    }

    private void catalogue() {
        while (true) {
            io.menu("Book catalogue", "1. Search", "2. Browse by category", "3. Add new title", "4. Add copies to a title", "5. Remove a title",
                    "6. View physical copies of a title", "7. Mark a copy lost / damaged / available", "0. Back");
            int c = io.askInt("Choose", 0, 7);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> searchCatalogue();
                    case 2 -> browseCategories();
                    case 3 -> {
                        Book b = ctx.catalog.addBook(admin, io.ask("ISBN"), io.ask("Title"), io.ask("Author"), io.ask("Category"),
                                io.askInt("Year", 1000, 2100), io.askInt("Number of copies", 1, 1000));
                        io.ok("Added \"" + b.getTitle() + "\" with ID " + b.getId() + ".");
                    }
                    case 4 -> {
                        Book b = ctx.catalog.addCopies(admin, io.askInt("Book ID", 1, Integer.MAX_VALUE), io.askInt("Copies to add", 1, 1000));
                        io.ok("\"" + b.getTitle() + "\" now has " + ctx.catalog.totalCopies(b.getId()) + " copies.");
                    }
                    case 5 -> {
                        int id = io.askInt("Book ID to remove", 1, Integer.MAX_VALUE);
                        if (io.confirm("Remove \"" + ctx.catalog.getBook(id).getTitle() + "\"?")) {
                            ctx.catalog.removeBook(admin, id);
                            io.ok("Title removed.");
                        }
                    }
                    case 6 -> showCopies(ctx.catalog.copiesOf(io.askInt("Book ID", 1, Integer.MAX_VALUE)));
                    case 7 -> {
                        showCopies(ctx.catalog.copiesOf(io.askInt("Book ID", 1, Integer.MAX_VALUE)));
                        int copyId = io.askInt("Copy ID", 1, Integer.MAX_VALUE);
                        String s = io.ask("New status: A = available, L = lost, D = damaged").toUpperCase();
                        CopyStatus status = s.equals("L") ? CopyStatus.LOST : s.equals("D") ? CopyStatus.DAMAGED : CopyStatus.AVAILABLE;
                        io.ok("Copy " + ctx.catalog.setCopyStatus(admin, copyId, status).getBarcode() + " is now " + status + ".");
                    }
                    default -> { }
                }
            });
        }
    }

    private void showCopies(List<BookCopy> list) {
        var active = ctx.circulation.activeLoans();
        io.table(List.of("Copy", "Barcode", "Status", "Held by"), list.stream().map(c -> List.of(String.valueOf(c.getId()), c.getBarcode(),
                c.getStatus().name(), active.stream().filter(l -> l.getCopyId() == c.getId()).findFirst()
                        .map(l -> ctx.reports.studentName(l.getStudentId())).orElse(""))).toList());
    }

    private void requests() {
        safely(() -> {
            var pending = ctx.circulation.pendingRequests();
            io.table(List.of("Req", "Student", "Book", "Available", "Requested"),
                    pending.stream().map(r -> List.of(String.valueOf(r.getId()), ctx.reports.studentName(r.getStudentId()),
                            ctx.reports.bookTitle(r.getBookId()), String.valueOf(ctx.catalog.availableCopies(r.getBookId())),
                            r.getRequestedAt().toLocalDate().toString())).toList());
            if (pending.isEmpty()) return;
            int id = io.askInt("Request ID to process (0 = back)", 0, Integer.MAX_VALUE);
            if (id == 0) return;
            String action = io.ask("A = approve and issue, R = reject").toUpperCase();
            if (action.equals("A")) {
                var loan = ctx.circulation.approve(admin, id);
                io.ok("Approved. Loan #" + loan.getId() + " issued, due " + loan.getDueDate() + ".");
            } else if (action.equals("R")) {
                ctx.circulation.reject(admin, id, io.ask("Reason"));
                io.ok("Request rejected.");
            }
        });
    }

    private void circulation() {
        while (true) {
            io.menu("Circulation", "1. Issued books", "2. Overdue books", "3. Issue a book at the desk", "4. Return a book", "5. Renew a loan", "0. Back");
            int c = io.askInt("Choose", 0, 5);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> showLoans(ctx.circulation.activeLoans(), true);
                    case 2 -> showLoans(ctx.circulation.overdueLoans(), true);
                    case 3 -> {
                        var loan = ctx.circulation.issueDirect(admin, io.askInt("Student ID", 1, Integer.MAX_VALUE), io.askInt("Book ID", 1, Integer.MAX_VALUE));
                        io.ok("Issued. Loan #" + loan.getId() + " due " + loan.getDueDate() + ".");
                    }
                    case 4 -> {
                        showLoans(ctx.circulation.activeLoans(), true);
                        int id = io.askInt("Loan ID being returned (0 = cancel)", 0, Integer.MAX_VALUE);
                        if (id > 0) {
                            ReturnResult r = ctx.circulation.returnBook(admin, id);
                            io.ok("Returned \"" + ctx.reports.bookTitle(r.loan().getBookId()) + "\".");
                            if (r.fine() != null)
                                io.warn(r.fine().getDaysLate() + " day(s) late. Fine: BDT " + String.format("%.2f", r.fine().getAmount()) + " (fine #" + r.fine().getId() + ").");
                        }
                    }
                    case 5 -> io.ok("New due date: " + ctx.circulation.renew(admin, io.askInt("Loan ID", 1, Integer.MAX_VALUE)).getDueDate());
                    default -> { }
                }
            });
        }
    }

    private void students() {
        while (true) {
            io.menu("Students", "1. List students", "2. Register a student", "3. Activate / deactivate an account", "4. A student's history", "0. Back");
            int c = io.askInt("Choose", 0, 4);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> io.table(List.of("ID", "Code", "Name", "Dept", "Active", "Books out", "Fines due"),
                            ctx.auth.students().stream().map(s -> List.of(String.valueOf(s.getId()), s.getStudentCode(), s.getFullName(), s.getDepartment(),
                                    s.isActive() ? "yes" : "NO", String.valueOf(ctx.circulation.activeLoansOf(s.getId()).size()),
                                    String.format("%.2f", ctx.fineService.outstandingFor(s.getId())))).toList());
                    case 2 -> {
                        Student s = ctx.auth.registerStudent(io.ask("Full name"), io.ask("Username"), io.ask("Email"), io.ask("Password"), io.ask("Department"));
                        io.ok("Registered " + s.getFullName() + " with code " + s.getStudentCode() + ".");
                    }
                    case 3 -> {
                        int id = io.askInt("Student ID", 1, Integer.MAX_VALUE);
                        boolean now = !ctx.auth.findStudent(id).isActive();
                        ctx.auth.setStudentActive(admin, id, now);
                        io.ok("Account is now " + (now ? "active." : "deactivated."));
                    }
                    case 4 -> showLoans(ctx.circulation.historyOf(io.askInt("Student ID", 1, Integer.MAX_VALUE)), false);
                    default -> { }
                }
            });
        }
    }

    private void fines() {
        while (true) {
            io.menu("Fines and payments", "1. Outstanding fines", "2. All fines", "3. Record a payment", "4. Waive a fine", "0. Back");
            int c = io.askInt("Choose", 0, 4);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> showFines(ctx.fineService.outstanding());
                    case 2 -> showFines(ctx.fineService.all());
                    case 3 -> {
                        var f = ctx.fineService.get(io.askInt("Fine ID", 1, Integer.MAX_VALUE));
                        System.out.printf("Balance: BDT %.2f%n", f.getBalance());
                        var p = ctx.fineService.pay(admin, f.getId(), io.askMoney("Amount received (BDT)"), io.ask("Method (Cash / bKash / Card)"));
                        io.ok(String.format("Payment of BDT %.2f recorded. Remaining: BDT %.2f", p.getAmount(), f.getBalance()));
                    }
                    case 4 -> {
                        ctx.fineService.waive(admin, io.askInt("Fine ID", 1, Integer.MAX_VALUE), io.ask("Reason for waiver"));
                        io.ok("Fine waived.");
                    }
                    default -> { }
                }
            });
        }
    }

    private void reports() {
        while (true) {
            io.menu("Reports", "1. Most borrowed books", "2. Loans by category", "3. Export all reports to CSV", "0. Back");
            int c = io.askInt("Choose", 0, 3);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> io.table(List.of("Rank", "Title", "Author", "Times borrowed"), rank(ctx.reports.topBooks(5)));
                    case 2 -> {
                        Map<String, Long> m = ctx.reports.loansByCategory();
                        io.table(List.of("Category", "Loans"), m.entrySet().stream().map(e -> List.of(e.getKey(), String.valueOf(e.getValue()))).toList());
                    }
                    case 3 -> {
                        Path dir = ctx.dataDir.resolveSibling("exports").resolve(ctx.clock.today().toString());
                        List<Path> files = ctx.reports.exportAll(admin, dir);
                        io.ok(files.size() + " CSV files written to " + dir.toAbsolutePath());
                    }
                    default -> { }
                }
            });
        }
    }

    private List<List<String>> rank(List<Book> books) {
        return java.util.stream.IntStream.range(0, books.size())
                .mapToObj(i -> List.of(String.valueOf(i + 1), books.get(i).getTitle(), books.get(i).getAuthor(), String.valueOf(books.get(i).getTimesBorrowed())))
                .toList();
    }

    private void system() {
        while (true) {
            io.menu("System tools", "1. Back up all data", "2. Recent activity (audit log)", "3. Run reminder scan now",
                    "4. DEMO: move system date forward", "5. DEMO: reset system date", "0. Back");
            int c = io.askInt("Choose", 0, 5);
            if (c == 0) return;
            safely(() -> {
                switch (c) {
                    case 1 -> io.ok("Backup saved to " + ctx.backup.backup(admin).toAbsolutePath());
                    case 2 -> ctx.audit.recent(15).forEach(System.out::println);
                    case 3 -> io.ok(ctx.notifier.runReminderScan() + " new reminder(s) created.");
                    case 4 -> {
                        ctx.clock.advanceDays(io.askInt("Days to move forward", 1, 365));
                        io.ok("System date is now " + ctx.clock.today() + ". Overdue books and fines will reflect this.");
                    }
                    case 5 -> {
                        ctx.clock.reset();
                        io.ok("System date reset to " + ctx.clock.today() + ".");
                    }
                    default -> { }
                }
            });
        }
    }
}
