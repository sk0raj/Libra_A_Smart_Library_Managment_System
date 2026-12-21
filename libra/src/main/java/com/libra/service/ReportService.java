package com.libra.service;

import com.libra.exception.LibraryException;
import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.CopyStatus;
import com.libra.model.Fine;
import com.libra.model.Loan;
import com.libra.model.Permission;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.CsvUtil;
import com.libra.util.LibraryClock;
import com.libra.util.LibraryConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Dashboard statistics, rankings and parallel CSV export. */
public class ReportService {
    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Loan> loans;
    private final Repository<User> users;
    private final AuthService auth;
    private final CirculationService circulation;
    private final FineService fineService;
    private final LibraryClock clock;
    private final AuditLog audit;

    public ReportService(Repository<Book> books, Repository<BookCopy> copies, Repository<Loan> loans, Repository<User> users, AuthService auth,
                         CirculationService circulation, FineService fineService, LibraryClock clock, AuditLog audit) {
        this.books = books;
        this.copies = copies;
        this.loans = loans;
        this.users = users;
        this.auth = auth;
        this.circulation = circulation;
        this.fineService = fineService;
        this.clock = clock;
        this.audit = audit;
    }

    public Map<String, String> dashboard() {
        List<Book> all = books.findAll();
        List<BookCopy> allCopies = copies.findAll();
        long available = allCopies.stream().filter(c -> c.getStatus() == CopyStatus.AVAILABLE).count();
        long issued = allCopies.stream().filter(c -> c.getStatus() == CopyStatus.ISSUED).count();
        long withdrawn = allCopies.size() - available - issued;
        Map<String, String> stats = new LinkedHashMap<>();
        stats.put("Book titles", String.valueOf(all.size()));
        stats.put("Total copies", String.valueOf(allCopies.size()));
        stats.put("Available copies", String.valueOf(available));
        stats.put("Copies on loan", String.valueOf(issued));
        stats.put("Lost / damaged copies", String.valueOf(withdrawn));
        stats.put("Active students", String.valueOf(auth.students().stream().filter(Student::isActive).count()));
        stats.put("Pending requests", String.valueOf(circulation.pendingRequests().size()));
        stats.put("Overdue books", String.valueOf(circulation.overdueLoans().size()));
        stats.put("Fines billed (BDT)", String.format("%.2f", fineService.totalBilled()));
        stats.put("Fines collected (BDT)", String.format("%.2f", fineService.totalCollected()));
        stats.put("Fines outstanding (BDT)", String.format("%.2f", fineService.totalOutstanding()));
        return stats;
    }

    public List<Book> topBooks(int n) {
        return books.findAll().stream()
                .filter(b -> b.getTimesBorrowed() > 0)
                .sorted(Comparator.comparingInt(Book::getTimesBorrowed).reversed().thenComparing(Book::getTitle))
                .limit(n).toList();
    }

    /** Loans per category, grouped with streams and sorted from most to least popular. */
    public Map<String, Long> loansByCategory() {
        Map<String, Long> counts = loans.findAll().stream()
                .map(l -> books.findById(l.getBookId()).map(Book::getCategory).orElse("Unknown"))
                .collect(Collectors.groupingBy(c -> c, Collectors.counting()));
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    /** Exports five CSV files at the same time, one task per file in a thread pool. */
    public List<Path> exportAll(User actor, Path directory) {
        AccessControl.require(actor, Permission.VIEW_REPORTS);
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new LibraryException("Cannot create export folder: " + e.getMessage());
        }
        List<Callable<Path>> tasks = List.of(
                csv(directory, "books.csv", List.of("ID", "ISBN", "Title", "Author", "Category", "Year", "Total", "Available", "Times borrowed"),
                        () -> books.findAll().stream().map(b -> List.of(String.valueOf(b.getId()), b.getIsbn(), b.getTitle(), b.getAuthor(),
                                b.getCategory(), String.valueOf(b.getYear()),
                                String.valueOf(copies.find(c -> c.getBookId() == b.getId()).size()),
                                String.valueOf(copies.find(c -> c.getBookId() == b.getId() && c.isAvailable()).size()),
                                String.valueOf(b.getTimesBorrowed()))).toList()),
                csv(directory, "students.csv", List.of("ID", "Code", "Name", "Username", "Email", "Department", "Active"),
                        () -> auth.students().stream().map(s -> List.of(String.valueOf(s.getId()), s.getStudentCode(), s.getFullName(),
                                s.getUsername(), s.getEmail(), s.getDepartment(), String.valueOf(s.isActive()))).toList()),
                csv(directory, "loans.csv", List.of("Loan", "Student", "Book", "Issued", "Due", "Returned", "Renewals"),
                        () -> loans.findAll().stream().map(l -> List.of(String.valueOf(l.getId()), studentName(l.getStudentId()),
                                bookTitle(l.getBookId()), l.getIssueDate().toString(), l.getDueDate().toString(),
                                l.getReturnDate() == null ? "" : l.getReturnDate().toString(), String.valueOf(l.getRenewals()))).toList()),
                csv(directory, "fines.csv", List.of("Fine", "Loan", "Student", "Days late", "Amount", "Paid", "Status"),
                        () -> fineService.all().stream().map(f -> List.of(String.valueOf(f.getId()), String.valueOf(f.getLoanId()),
                                studentName(f.getStudentId()), String.valueOf(f.getDaysLate()), String.format("%.2f", f.getAmount()),
                                String.format("%.2f", f.getPaidAmount()), f.getStatus().name())).toList()),
                csv(directory, "overdue.csv", List.of("Loan", "Student", "Book", "Due", "Days late", "Fine so far"),
                        () -> circulation.overdueLoans().stream().map(l -> List.of(String.valueOf(l.getId()), studentName(l.getStudentId()),
                                bookTitle(l.getBookId()), l.getDueDate().toString(), String.valueOf(l.daysLate(clock.today())),
                                String.format("%.2f", l.daysLate(clock.today()) * LibraryConfig.FINE_PER_DAY))).toList()));

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Path> written = new ArrayList<>();
            for (Future<Path> f : pool.invokeAll(tasks)) written.add(f.get());
            audit.log(actor, "EXPORT", written.size() + " CSV files to " + directory);
            return written;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LibraryException("Export was interrupted.");
        } catch (ExecutionException e) {
            throw new LibraryException("Export failed: " + e.getCause().getMessage());
        } finally {
            pool.shutdown();
        }
    }

    private Callable<Path> csv(Path dir, String name, List<String> header, Supplier<List<List<String>>> rows) {
        return () -> {
            Path file = dir.resolve(name);
            CsvUtil.write(file, header, rows.get());
            return file;
        };
    }

    public String studentName(int id) { return users.findById(id).map(User::getFullName).orElse("?"); }
    public String bookTitle(int id) { return books.findById(id).map(Book::getTitle).orElse("?"); }
}
