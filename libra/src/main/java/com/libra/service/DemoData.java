package com.libra.service;

import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.Loan;
import com.libra.model.Student;
import com.libra.util.LibraryConfig;
import java.time.LocalDate;

/** First-run sample data: 1 admin, 5 students, 20 books and a few loans (one overdue) so every feature can be shown. */
public final class DemoData {
    private DemoData() { }

    public static void seedIfEmpty(LibraryContext ctx) {
        if (ctx.userRepo.count() > 0) return;
        ctx.auth.createAdmin("Library Administrator", "admin", "admin@bubt.edu.bd", "admin123");

        Student tanvir = ctx.auth.registerStudent("Tanvir Hasan", "student", "tanvir@bubt.edu.bd", "student123", "CSE");
        Student rafiul = ctx.auth.registerStudent("Rafiul Karim", "rafiul", "rafiul@bubt.edu.bd", "student123", "CSE");
        Student ayesha = ctx.auth.registerStudent("Ayesha Rahman", "ayesha", "ayesha@bubt.edu.bd", "student123", "EEE");
        ctx.auth.registerStudent("Nusrat Jahan", "nusrat", "nusrat@bubt.edu.bd", "student123", "BBA");
        ctx.auth.registerStudent("Mahin Chowdhury", "mahin", "mahin@bubt.edu.bd", "student123", "CSE");

        Object[][] data = {
            {"9780134685991", "Effective Java", "Joshua Bloch", "Programming", 2018, 3},
            {"9780132350884", "Clean Code", "Robert C. Martin", "Programming", 2008, 2},
            {"9780596007126", "Head First Design Patterns", "Eric Freeman", "Programming", 2004, 2},
            {"9780201633610", "Design Patterns", "Erich Gamma", "Programming", 1994, 1},
            {"9780321356680", "Java: The Complete Reference", "Herbert Schildt", "Programming", 2021, 4},
            {"9780262033848", "Introduction to Algorithms", "Thomas H. Cormen", "Algorithms", 2009, 3},
            {"9780321573513", "Algorithms", "Robert Sedgewick", "Algorithms", 2011, 2},
            {"9781119800361", "Operating System Concepts", "Abraham Silberschatz", "Systems", 2018, 3},
            {"9780133594140", "Computer Networking", "James Kurose", "Systems", 2016, 2},
            {"9780073523323", "Database System Concepts", "Abraham Silberschatz", "Databases", 2019, 3},
            {"9780133970777", "Database Systems", "Ramez Elmasri", "Databases", 2015, 2},
            {"9780136042594", "Artificial Intelligence: A Modern Approach", "Stuart Russell", "Artificial Intelligence", 2020, 2},
            {"9781492032649", "Hands-On Machine Learning", "Aurelien Geron", "Artificial Intelligence", 2019, 2},
            {"9780073383095", "Discrete Mathematics and Its Applications", "Kenneth Rosen", "Mathematics", 2018, 3},
            {"9781119496243", "Advanced Engineering Mathematics", "Erwin Kreyszig", "Mathematics", 2011, 2},
            {"9780135166307", "Software Engineering", "Ian Sommerville", "Software Engineering", 2015, 2},
            {"9780321125217", "Domain-Driven Design", "Eric Evans", "Software Engineering", 2003, 1},
            {"9780062316097", "Sapiens", "Yuval Noah Harari", "General", 2015, 2},
            {"9780743273565", "The Great Gatsby", "F. Scott Fitzgerald", "Literature", 1925, 2},
            {"9780140449136", "Crime and Punishment", "Fyodor Dostoevsky", "Literature", 1866, 1},
        };
        for (Object[] d : data) {
            ctx.catalog.addBook(ctx.auth.findByUsername("admin").orElseThrow(), (String) d[0], (String) d[1], (String) d[2],
                    (String) d[3], (Integer) d[4], (Integer) d[5]);
        }

        LocalDate today = ctx.clock.today();
        // Tanvir: one overdue loan, one old late return (unpaid fine), one on-time return.
        lend(ctx, tanvir, title(ctx, "Introduction to Algorithms"), today.minusDays(20), null);
        lend(ctx, tanvir, title(ctx, "Operating System Concepts"), today.minusDays(60), today.minusDays(50));
        lend(ctx, tanvir, title(ctx, "Database System Concepts"), today.minusDays(50), today.minusDays(30));
        // Rafiul and Ayesha: current loans.
        lend(ctx, rafiul, title(ctx, "Discrete Mathematics and Its Applications"), today.minusDays(16), null);
        lend(ctx, ayesha, title(ctx, "Design Patterns"), today.minusDays(5), null);
        lend(ctx, rafiul, title(ctx, "Clean Code"), today.minusDays(3), null);
        // A pending request waiting for the admin.
        ctx.circulation.requestBook(tanvir, title(ctx, "Effective Java").getId());
        ctx.notifier.runReminderScan();
    }

    private static Book title(LibraryContext ctx, String name) {
        return ctx.bookRepo.find(b -> b.getTitle().equals(name)).get(0);
    }

    /** Writes a loan directly (with back-dated dates) the way the circulation desk would have done earlier. */
    private static Loan lend(LibraryContext ctx, Student s, Book b, LocalDate issued, LocalDate returned) {
        BookCopy copy = ctx.copyRepo.find(c -> c.getBookId() == b.getId() && c.isAvailable()).get(0);
        copy.checkOut();
        b.recordBorrow();
        Loan loan = new Loan(ctx.loanRepo.nextId(), s.getId(), b.getId(), copy.getId(), issued, issued.plusDays(LibraryConfig.LOAN_DAYS));
        if (returned != null) {
            loan.markReturned(returned);
            copy.checkIn();
        }
        ctx.loanRepo.save(loan);
        ctx.copyRepo.save(copy);
        ctx.bookRepo.save(b);
        if (returned != null) ctx.fineService.createFineIfLate(loan);
        return loan;
    }
}
