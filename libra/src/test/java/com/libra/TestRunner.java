package com.libra;

import com.libra.exception.AccessDeniedException;
import com.libra.exception.AuthenticationException;
import com.libra.exception.LibraryException;
import com.libra.exception.RuleViolationException;
import com.libra.exception.ValidationException;
import com.libra.model.*;
import com.libra.service.*;
import com.libra.service.CirculationService.ReturnResult;
import com.libra.util.PasswordHasher;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dependency-free test runner (no JUnit download needed). Each test builds a fresh library in a temporary folder.
 * Run with:  java -cp out com.libra.TestRunner
 */
public class TestRunner {
    interface Body { void run() throws Exception; }

    private static int passed = 0;
    private static final List<String> failures = new ArrayList<>();

    // ------------------------------------------------------------ fixture helpers
    private static LibraryContext ctx;
    private static User admin;
    private static Student s1, s2, s3;

    private static void fresh() throws Exception {
        Path dir = Files.createTempDirectory("libra-test").resolve("data");
        ctx = new LibraryContext(dir);
        admin = ctx.auth.createAdmin("Admin", "admin", "a@x.com", "admin123");
        s1 = ctx.auth.registerStudent("Student One", "one", "one@x.com", "secret1", "CSE");
        s2 = ctx.auth.registerStudent("Student Two", "two", "two@x.com", "secret2", "EEE");
        s3 = ctx.auth.registerStudent("Student Three", "three", "three@x.com", "secret3", "BBA");
    }

    private static Book book(String n, String author, String cat, int copies) {
        return ctx.catalog.addBook(admin, "ISBN-" + n, "Book " + n, author, cat, 2020, copies);
    }

    private static Loan issue(Student s, Book b) { return ctx.circulation.issueDirect(admin, s.getId(), b.getId()); }

    // ------------------------------------------------------------ assertions
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void equal(Object expected, Object actual, String what) {
        if (!expected.equals(actual)) throw new AssertionError(what + ": expected " + expected + " but was " + actual);
    }
    private static void throwsEx(Class<? extends LibraryException> type, Runnable r) {
        try {
            r.run();
        } catch (LibraryException e) {
            if (type.isInstance(e)) return;
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }

    private static void test(String name, Body body) {
        try {
            fresh();
            body.run();
            passed++;
            System.out.println("  PASS  " + name);
        } catch (Throwable t) {
            failures.add(name + " -> " + t);
            System.out.println("  FAIL  " + name + "  (" + t + ")");
        }
    }

    // ------------------------------------------------------------ tests
    public static void main(String[] args) {
        System.out.println("Libra test run\n");

        test("Password hashing is salted and verifiable", () -> {
            String s1 = PasswordHasher.newSalt(), s2 = PasswordHasher.newSalt();
            check(!s1.equals(s2), "salts should differ");
            String h = PasswordHasher.hash("pw12345", s1);
            check(PasswordHasher.matches("pw12345", s1, h), "correct password must match");
            check(!PasswordHasher.matches("wrong", s1, h), "wrong password must not match");
            check(!h.equals(PasswordHasher.hash("pw12345", s2)), "same password, different salt -> different hash");
        });
        test("Administrator can log in", () -> equal(Role.ADMIN, ctx.auth.login("admin", "admin123", Role.ADMIN).getRole(), "role"));
        test("Wrong password is rejected", () -> throwsEx(AuthenticationException.class, () -> ctx.auth.login("one", "bad", Role.STUDENT)));
        test("Wrong role is rejected", () -> throwsEx(AuthenticationException.class, () -> ctx.auth.login("one", "secret1", Role.ADMIN)));
        test("Five failed logins lock the account for 5 minutes", () -> {
            for (int i = 0; i < 5; i++) { try { ctx.auth.login("one", "bad", Role.STUDENT); } catch (AuthenticationException ignored) { } }
            throwsEx(AuthenticationException.class, () -> ctx.auth.login("one", "secret1", Role.STUDENT));
            ctx.clock.advanceDays(1);
            equal("one", ctx.auth.login("one", "secret1", Role.STUDENT).getUsername(), "login after lock expiry");
        });
        test("Registration validates input and rejects duplicates", () -> {
            throwsEx(ValidationException.class, () -> ctx.auth.registerStudent("X", "one", "x@x.com", "secret1", "CSE"));
            throwsEx(ValidationException.class, () -> ctx.auth.registerStudent("X", "newuser", "bad-email", "secret1", "CSE"));
            throwsEx(ValidationException.class, () -> ctx.auth.registerStudent("X", "newuser", "x@x.com", "123", "CSE"));
            check(s1.getStudentCode().startsWith("S"), "student code format");
        });
        test("Student cannot manage books (permission denied)", () ->
                throwsEx(AccessDeniedException.class, () -> ctx.catalog.addBook(s1, "I", "T", "A", "C", 2020, 1)));
        test("Duplicate ISBN is refused", () -> {
            book("1", "A", "Programming", 1);
            throwsEx(ValidationException.class, () -> ctx.catalog.addBook(admin, "ISBN-1", "Other", "B", "C", 2020, 1));
        });
        test("Search by keyword, category and availability", () -> {
            book("1", "Joshua Bloch", "Programming", 1);
            Book b2 = book("2", "Someone", "Mathematics", 1);
            equal(1, ctx.catalog.search("bloch").size(), "author search");
            equal(1, ctx.catalog.find("", "mathematics", false).size(), "category filter");
            issue(s1, b2);
            equal(1, ctx.catalog.find("", null, true).size(), "available-only filter");
        });
        test("Request, approve and issue a book (14-day loan)", () -> {
            Book b = book("1", "A", "Programming", 2);
            BorrowRequest r = ctx.circulation.requestBook(s1, b.getId());
            Loan loan = ctx.circulation.approve(admin, r.getId());
            equal(ctx.clock.today().plusDays(14), loan.getDueDate(), "due date");
            equal(1, ctx.catalog.availableCopies(b.getId()), "available copies");
            equal(RequestStatus.APPROVED, r.getStatus(), "request status");
        });
        test("Fourth book for one student is refused", () -> {
            for (int i = 1; i <= 3; i++) issue(s1, book("" + i, "A", "C", 1));
            Book fourth = book("4", "A", "C", 1);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.requestBook(s1, fourth.getId()));
            throwsEx(RuleViolationException.class, () -> issue(s1, fourth));
        });
        test("Student cannot approve requests or renew another student's loan", () -> {
            Book b = book("1", "A", "C", 2);
            BorrowRequest r = ctx.circulation.requestBook(s1, b.getId());
            throwsEx(AccessDeniedException.class, () -> ctx.circulation.approve(s2, r.getId()));
            Loan l = issue(s2, b);
            throwsEx(AccessDeniedException.class, () -> ctx.circulation.renew(s1, l.getId()));
        });
        test("Two threads cannot both take the last copy", () -> {
            Book b = book("1", "A", "C", 1);
            BorrowRequest r1 = ctx.circulation.requestBook(s1, b.getId());
            BorrowRequest r2 = ctx.circulation.requestBook(s2, b.getId());
            AtomicInteger ok = new AtomicInteger();
            CountDownLatch go = new CountDownLatch(1);
            Runnable t1 = () -> { try { go.await(); ctx.circulation.approve(admin, r1.getId()); ok.incrementAndGet(); } catch (Exception ignored) { } };
            Runnable t2 = () -> { try { go.await(); ctx.circulation.approve(admin, r2.getId()); ok.incrementAndGet(); } catch (Exception ignored) { } };
            Thread a = new Thread(t1), c = new Thread(t2);
            a.start(); c.start(); go.countDown(); a.join(); c.join();
            equal(1, ok.get(), "successful approvals");
            equal(0, ctx.catalog.availableCopies(b.getId()), "copies left");
        });
        test("On-time return creates no fine", () -> {
            Loan l = issue(s1, book("1", "A", "C", 1));
            ReturnResult r = ctx.circulation.returnBook(admin, l.getId());
            check(r.fine() == null, "no fine expected");
        });
        test("Book returned 3 days late costs BDT 30", () -> {
            Loan l = issue(s1, book("1", "A", "C", 1));
            ctx.clock.advanceDays(17);
            ReturnResult r = ctx.circulation.returnBook(admin, l.getId());
            equal(3, r.fine().getDaysLate(), "days late");
            equal(30.0, r.fine().getAmount(), "fine amount");
        });
        test("Fine supports partial payment, rejects overpayment, and can be waived", () -> {
            Loan l = issue(s1, book("1", "A", "C", 1));
            ctx.clock.advanceDays(19);
            Fine f = ctx.circulation.returnBook(admin, l.getId()).fine();   // 5 days -> 50
            ctx.fineService.pay(admin, f.getId(), 20, "Cash");
            equal(FineStatus.PARTIAL, f.getStatus(), "after partial payment");
            throwsEx(ValidationException.class, () -> ctx.fineService.pay(admin, f.getId(), 100, "Cash"));
            ctx.fineService.pay(admin, f.getId(), 30, "bKash");
            equal(FineStatus.PAID, f.getStatus(), "after full payment");
            Loan l2 = issue(s1, book("2", "A", "C", 1));
            ctx.clock.advanceDays(16);
            Fine f2 = ctx.circulation.returnBook(admin, l2.getId()).fine();
            ctx.fineService.waive(admin, f2.getId(), "Library closed");
            equal(0.0, ctx.fineService.outstandingFor(s1.getId()), "balance after waiver");
        });
        test("Unpaid fines of BDT 100 or more block borrowing", () -> {
            Loan l = issue(s1, book("1", "A", "C", 1));
            ctx.clock.advanceDays(24);                                   // 10 days late = 100
            ctx.circulation.returnBook(admin, l.getId());
            Book other = book("2", "A", "C", 1);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.requestBook(s1, other.getId()));
            ctx.fineService.pay(admin, ctx.fineService.forStudent(s1.getId()).get(0).getId(), 100, "Cash");
            ctx.circulation.requestBook(s1, other.getId());              // allowed again
        });
        test("Renewal: +7 days, max 2, not when overdue", () -> {
            Loan l = issue(s1, book("1", "A", "C", 1));
            var due = l.getDueDate();
            ctx.circulation.renew(s1, l.getId());
            equal(due.plusDays(7), l.getDueDate(), "after first renewal");
            ctx.circulation.renew(s1, l.getId());
            throwsEx(RuleViolationException.class, () -> ctx.circulation.renew(s1, l.getId()));
            Loan l2 = issue(s1, book("2", "A", "C", 1));
            ctx.clock.advanceDays(15);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.renew(s1, l2.getId()));
        });
        test("Reservation queue: returned copy creates a request for the first waiting student", () -> {
            Book b = book("1", "A", "C", 1);
            Loan l = issue(s1, b);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.requestBook(s2, b.getId()));
            ctx.circulation.reserve(s2, b.getId());
            throwsEx(RuleViolationException.class, () -> ctx.circulation.renew(s1, l.getId()));  // someone is waiting
            ctx.circulation.returnBook(admin, l.getId());
            equal(1, ctx.circulation.pendingRequestsOf(s2.getId()).size(), "auto-created request");
            check(ctx.notifier.unreadCount(s2.getId()) >= 1, "notification for waiting student");
        });
        test("Reserving an available book is refused", () -> {
            Book b = book("1", "A", "C", 1);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.reserve(s1, b.getId()));
        });
        test("Student can cancel a pending request", () -> {
            Book b = book("1", "A", "C", 1);
            BorrowRequest r = ctx.circulation.requestBook(s1, b.getId());
            ctx.circulation.cancelRequest(s1, r.getId());
            equal(RequestStatus.CANCELLED, r.getStatus(), "status");
        });
        test("A title with copies on loan cannot be removed", () -> {
            Book b = book("1", "A", "C", 1);
            issue(s1, b);
            throwsEx(RuleViolationException.class, () -> ctx.catalog.removeBook(admin, b.getId()));
        });
        test("Recommendations favour the student's author and category", () -> {
            Loan l = issue(s1, book("1", "Joshua Bloch", "Programming", 1));
            ctx.circulation.returnBook(admin, l.getId());
            book("2", "Someone Else", "Cooking", 3);
            Book match = book("3", "Joshua Bloch", "Programming", 1);
            var recs = ctx.recommender.recommend(s1.getId(), 5);
            equal(match.getId(), recs.get(0).book().getId(), "top recommendation");
        });
        test("Reminder scan creates due/overdue notices once per day", () -> {
            issue(s1, book("1", "A", "C", 1));
            ctx.clock.advanceDays(13);
            equal(1, ctx.notifier.runReminderScan(), "first scan");
            equal(0, ctx.notifier.runReminderScan(), "second scan the same day");
            ctx.clock.advanceDays(3);
            equal(1, ctx.notifier.runReminderScan(), "overdue notice");
        });
        test("Data survives a restart (files are reloaded)", () -> {
            Book b = book("1", "A", "C", 2);
            issue(s1, b);
            LibraryContext again = new LibraryContext(ctx.dataDir);
            equal(1, again.bookRepo.count(), "books reloaded");
            equal(1, again.circulation.activeLoans().size(), "loans reloaded");
            equal(1, again.catalog.availableCopies(b.getId()), "available copies reloaded");
            equal(2, again.copyRepo.count(), "copies reloaded");
            equal("Admin", again.auth.login("admin", "admin123", Role.ADMIN).getFullName(), "login after restart");
        });
        test("CSV export writes five files in parallel", () -> {
            issue(s1, book("1", "Author, With Comma", "C", 1));
            List<Path> files = ctx.reports.exportAll(admin, ctx.dataDir.resolveSibling("exports"));
            equal(5, files.size(), "file count");
            String books = Files.readString(ctx.dataDir.resolveSibling("exports").resolve("books.csv"));
            check(books.contains("\"Author, With Comma\""), "comma value must be quoted");
            throwsEx(AccessDeniedException.class, () -> ctx.reports.exportAll(s1, ctx.dataDir.resolveSibling("x")));
        });
        test("Each loan takes a different physical copy; a return frees that same copy", () -> {
            Book b = book("1", "A", "C", 2);
            Loan l1 = issue(s1, b), l2 = issue(s2, b);
            check(l1.getCopyId() != l2.getCopyId(), "loans must hold different copies");
            ctx.circulation.returnBook(admin, l1.getId());
            check(ctx.copyRepo.findById(l1.getCopyId()).get().isAvailable(), "returned copy is back on the shelf");
            check(!ctx.copyRepo.findById(l2.getCopyId()).get().isAvailable(), "other copy is still issued");
        });
        test("A damaged copy is not lent; it can be restored; issued copies cannot be changed", () -> {
            Book b = book("1", "A", "C", 1);
            BookCopy copy = ctx.catalog.copiesOf(b.getId()).get(0);
            ctx.catalog.setCopyStatus(admin, copy.getId(), CopyStatus.DAMAGED);
            throwsEx(RuleViolationException.class, () -> ctx.circulation.requestBook(s1, b.getId()));
            ctx.catalog.setCopyStatus(admin, copy.getId(), CopyStatus.AVAILABLE);
            issue(s1, b);
            throwsEx(RuleViolationException.class, () -> ctx.catalog.setCopyStatus(admin, copy.getId(), CopyStatus.LOST));
        });
        test("Student cannot change a copy's status", () -> {
            Book b = book("1", "A", "C", 1);
            throwsEx(AccessDeniedException.class, () -> ctx.catalog.setCopyStatus(s1, ctx.catalog.copiesOf(b.getId()).get(0).getId(), CopyStatus.LOST));
        });
        test("Backup copies the data files", () -> {
            book("1", "A", "C", 1);
            Path target = ctx.backup.backup(admin);
            check(Files.exists(target.resolve("books.dat")), "books.dat in backup");
        });
        test("Demo data loads and contains an overdue loan and an unpaid fine", () -> {
            LibraryContext demo = new LibraryContext(Files.createTempDirectory("libra-demo").resolve("data"));
            DemoData.seedIfEmpty(demo);
            equal(20, demo.bookRepo.count(), "books");
            equal(2, demo.circulation.overdueLoans().size(), "overdue loans (Tanvir 6 days, Rafiul 2 days)");
            check(demo.fineService.totalOutstanding() > 0, "unpaid fine");
            equal(Role.STUDENT, demo.auth.login("student", "student123", Role.STUDENT).getRole(), "demo student login");
        });

        System.out.println("\n" + passed + " passed, " + failures.size() + " failed");
        failures.forEach(f -> System.out.println("  FAILED: " + f));
        System.exit(failures.isEmpty() ? 0 : 1);
    }
}
