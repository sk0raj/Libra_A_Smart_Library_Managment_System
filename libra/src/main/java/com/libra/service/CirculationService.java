package com.libra.service;

import com.libra.exception.AccessDeniedException;
import com.libra.exception.NotFoundException;
import com.libra.exception.RuleViolationException;
import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.BorrowRequest;
import com.libra.model.Fine;
import com.libra.model.Loan;
import com.libra.model.Permission;
import com.libra.model.RequestStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Student;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.LibraryClock;
import com.libra.util.LibraryConfig;
import java.util.List;
import java.util.Optional;

/**
 * The lending cycle: request -> approve -> issue -> (renew) -> return -> fine, plus reservations.
 * Every public method that changes data is synchronized so two users can never take the last copy at once.
 */
public class CirculationService {
    /** Result of returning a book; {@code fine} is null when the book was on time. */
    public record ReturnResult(Loan loan, Fine fine) { }

    private final Repository<User> users;
    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<BorrowRequest> requests;
    private final Repository<Loan> loans;
    private final Repository<Reservation> reservations;
    private final FineService fineService;
    private final NotificationService notifier;
    private final AuditLog audit;
    private final LibraryClock clock;

    public CirculationService(Repository<User> users, Repository<Book> books, Repository<BookCopy> copies, Repository<BorrowRequest> requests,
                              Repository<Loan> loans, Repository<Reservation> reservations, FineService fineService,
                              NotificationService notifier, AuditLog audit, LibraryClock clock) {
        this.users = users;
        this.books = books;
        this.copies = copies;
        this.requests = requests;
        this.loans = loans;
        this.reservations = reservations;
        this.fineService = fineService;
        this.notifier = notifier;
        this.audit = audit;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- requests
    public synchronized BorrowRequest requestBook(User actor, int bookId) {
        AccessControl.require(actor, Permission.REQUEST_BOOKS);
        Student student = student(actor.getId());
        Book book = book(bookId);
        checkBorrowingRights(student, book);
        if (activeLoansOf(student.getId()).size() + pendingRequestsOf(student.getId()).size() >= LibraryConfig.MAX_ACTIVE_LOANS)
            throw new RuleViolationException("Limit reached: you may hold or request at most " + LibraryConfig.MAX_ACTIVE_LOANS + " books.");
        if (!pendingRequestsOf(student.getId()).stream().filter(r -> r.getBookId() == bookId).toList().isEmpty())
            throw new RuleViolationException("You already have a pending request for this book.");
        if (freeCopy(bookId).isEmpty())
            throw new RuleViolationException("No copy is available right now. You can reserve it to join the waiting list.");
        BorrowRequest request = requests.save(new BorrowRequest(requests.nextId(), student.getId(), bookId, clock.now()));
        audit.log(actor, "REQUEST", "request #" + request.getId() + " for " + book.getTitle());
        return request;
    }

    public synchronized void cancelRequest(User actor, int requestId) {
        BorrowRequest r = request(requestId);
        if (r.getStudentId() != actor.getId()) throw new AccessDeniedException("You can only cancel your own requests.");
        if (r.getStatus() != RequestStatus.PENDING) throw new RuleViolationException("Only pending requests can be cancelled.");
        r.resolve(RequestStatus.CANCELLED, null, clock.now(), "Cancelled by student");
        requests.save(r);
    }

    public synchronized Loan approve(User actor, int requestId) {
        AccessControl.require(actor, Permission.PROCESS_REQUESTS);
        BorrowRequest r = request(requestId);
        if (r.getStatus() != RequestStatus.PENDING) throw new RuleViolationException("Request #" + requestId + " is not pending.");
        Loan loan = issue(student(r.getStudentId()), book(r.getBookId()), actor);
        r.resolve(RequestStatus.APPROVED, actor.getId(), clock.now(), "Issued as loan #" + loan.getId());
        requests.save(r);
        return loan;
    }

    public synchronized void reject(User actor, int requestId, String remark) {
        AccessControl.require(actor, Permission.PROCESS_REQUESTS);
        BorrowRequest r = request(requestId);
        if (r.getStatus() != RequestStatus.PENDING) throw new RuleViolationException("Request #" + requestId + " is not pending.");
        r.resolve(RequestStatus.REJECTED, actor.getId(), clock.now(), remark);
        requests.save(r);
        notifier.notifyUser(r.getStudentId(), "Your request for \"" + book(r.getBookId()).getTitle() + "\" was rejected. " + (remark == null ? "" : remark));
        audit.log(actor, "REJECT", "request #" + requestId);
    }

    // ---------------------------------------------------------------- issue / return / renew
    /** Walk-in issue at the desk, without a prior online request. */
    public synchronized Loan issueDirect(User actor, int studentId, int bookId) {
        AccessControl.require(actor, Permission.ISSUE_RETURN);
        return issue(student(studentId), book(bookId), actor);
    }

    public synchronized ReturnResult returnBook(User actor, int loanId) {
        AccessControl.require(actor, Permission.ISSUE_RETURN);
        Loan loan = loan(loanId);
        if (loan.isReturned()) throw new RuleViolationException("Loan #" + loanId + " was already returned.");
        Book book = book(loan.getBookId());
        BookCopy copy = copies.findById(loan.getCopyId()).orElseThrow(() -> new NotFoundException("Copy of loan #" + loanId + " was not found."));
        loan.markReturned(clock.today());
        copy.checkIn();
        loans.save(loan);
        copies.save(copy);
        Fine fine = fineService.createFineIfLate(loan).orElse(null);
        notifier.notifyUser(loan.getStudentId(), "\"" + book.getTitle() + "\" was returned. Thank you!");
        promoteReservation(book);
        audit.log(actor, "RETURN", "loan #" + loanId + (fine != null ? " late " + fine.getDaysLate() + "d" : ""));
        return new ReturnResult(loan, fine);
    }

    public synchronized Loan renew(User actor, int loanId) {
        Loan loan = loan(loanId);
        if (!actor.can(Permission.ISSUE_RETURN)) {
            AccessControl.require(actor, Permission.VIEW_OWN_RECORDS);
            if (loan.getStudentId() != actor.getId()) throw new AccessDeniedException("You can only renew your own books.");
        }
        if (loan.isReturned()) throw new RuleViolationException("This book was already returned.");
        if (loan.isOverdue(clock.today())) throw new RuleViolationException("Overdue books cannot be renewed. Please return it and pay any fine.");
        if (loan.getRenewals() >= LibraryConfig.MAX_RENEWALS)
            throw new RuleViolationException("Renewal limit (" + LibraryConfig.MAX_RENEWALS + ") reached for this loan.");
        if (!waitingFor(loan.getBookId()).isEmpty())
            throw new RuleViolationException("Another student is waiting for this book, so it cannot be renewed.");
        loan.renew(LibraryConfig.RENEWAL_DAYS);
        loans.save(loan);
        audit.log(actor, "RENEW", "loan #" + loanId + " new due " + loan.getDueDate());
        return loan;
    }

    // ---------------------------------------------------------------- reservations
    public synchronized Reservation reserve(User actor, int bookId) {
        AccessControl.require(actor, Permission.REQUEST_BOOKS);
        Student student = student(actor.getId());
        Book book = book(bookId);
        if (freeCopy(bookId).isPresent()) throw new RuleViolationException("A copy is available now - send a borrow request instead.");
        if (activeLoansOf(student.getId()).stream().anyMatch(l -> l.getBookId() == bookId))
            throw new RuleViolationException("You are already borrowing this book.");
        if (reservationsOf(student.getId()).stream().anyMatch(r -> r.getBookId() == bookId))
            throw new RuleViolationException("You are already on the waiting list for this book.");
        Reservation r = reservations.save(new Reservation(reservations.nextId(), student.getId(), bookId, clock.now()));
        audit.log(actor, "RESERVE", book.getTitle());
        return r;
    }

    public synchronized void cancelReservation(User actor, int reservationId) {
        Reservation r = reservations.findById(reservationId).orElseThrow(() -> new NotFoundException("Reservation not found."));
        if (r.getStudentId() != actor.getId()) throw new AccessDeniedException("You can only cancel your own reservations.");
        r.setStatus(ReservationStatus.CANCELLED);
        reservations.save(r);
    }

    /** When a copy comes back, the first waiting student automatically gets a pending request and a notification. */
    private void promoteReservation(Book book) {
        if (freeCopy(book.getId()).isEmpty()) return;
        List<Reservation> queue = waitingFor(book.getId());
        if (queue.isEmpty()) return;
        Reservation first = queue.get(0);
        first.setStatus(ReservationStatus.FULFILLED);
        reservations.save(first);
        requests.save(new BorrowRequest(requests.nextId(), first.getStudentId(), book.getId(), clock.now()));
        notifier.notifyUser(first.getStudentId(), "\"" + book.getTitle() + "\" is now available. A borrow request was created for you and is waiting for approval.");
    }

    // ---------------------------------------------------------------- internal helpers
    private Loan issue(Student student, Book book, User actor) {
        checkBorrowingRights(student, book);
        if (activeLoansOf(student.getId()).size() >= LibraryConfig.MAX_ACTIVE_LOANS)
            throw new RuleViolationException(student.getFullName() + " already holds " + LibraryConfig.MAX_ACTIVE_LOANS + " books.");
        BookCopy copy = freeCopy(book.getId())
                .orElseThrow(() -> new RuleViolationException("No copy of \"" + book.getTitle() + "\" is available."));
        copy.checkOut();
        copies.save(copy);
        book.recordBorrow();
        books.save(book);
        Loan loan = loans.save(new Loan(loans.nextId(), student.getId(), book.getId(), copy.getId(), clock.today(),
                clock.today().plusDays(LibraryConfig.LOAN_DAYS)));
        notifier.notifyUser(student.getId(), "\"" + book.getTitle() + "\" was issued to you. Due date: " + loan.getDueDate() + ".");
        audit.log(actor, "ISSUE", "loan #" + loan.getId() + " " + book.getTitle() + " -> " + student.getStudentCode());
        return loan;
    }

    private void checkBorrowingRights(Student student, Book book) {
        if (!student.isActive()) throw new RuleViolationException("This student account is inactive.");
        double owed = fineService.outstandingFor(student.getId());
        if (owed >= LibraryConfig.BORROW_BLOCK_FINE)
            throw new RuleViolationException("Borrowing is blocked: unpaid fines of BDT " + String.format("%.2f", owed)
                    + " (limit BDT " + String.format("%.0f", LibraryConfig.BORROW_BLOCK_FINE) + "). Please pay at the desk.");
        if (activeLoansOf(student.getId()).stream().anyMatch(l -> l.getBookId() == book.getId()))
            throw new RuleViolationException("This student already has a copy of \"" + book.getTitle() + "\".");
    }

    /** The first physical copy of the title that is on the shelf, if any. */
    private Optional<BookCopy> freeCopy(int bookId) {
        return copies.find(c -> c.getBookId() == bookId && c.isAvailable()).stream().findFirst();
    }

    private Student student(int id) {
        return users.findById(id).filter(u -> u instanceof Student).map(u -> (Student) u)
                .orElseThrow(() -> new NotFoundException("Student #" + id + " was not found."));
    }
    private Book book(int id) { return books.findById(id).orElseThrow(() -> new NotFoundException("Book #" + id + " was not found.")); }
    private BorrowRequest request(int id) { return requests.findById(id).orElseThrow(() -> new NotFoundException("Request #" + id + " was not found.")); }
    private Loan loan(int id) { return loans.findById(id).orElseThrow(() -> new NotFoundException("Loan #" + id + " was not found.")); }

    // ---------------------------------------------------------------- queries
    public List<BorrowRequest> pendingRequests() { return requests.find(r -> r.getStatus() == RequestStatus.PENDING); }
    public List<BorrowRequest> pendingRequestsOf(int studentId) { return requests.find(r -> r.getStudentId() == studentId && r.getStatus() == RequestStatus.PENDING); }
    public List<BorrowRequest> requestsOf(int studentId) { return requests.find(r -> r.getStudentId() == studentId); }
    public List<Loan> activeLoans() { return loans.find(Loan::isActive); }
    public List<Loan> activeLoansOf(int studentId) { return loans.find(l -> l.isActive() && l.getStudentId() == studentId); }
    public List<Loan> historyOf(int studentId) { return loans.find(l -> l.getStudentId() == studentId); }
    public List<Loan> overdueLoans() { return loans.find(l -> l.isOverdue(clock.today())); }
    public List<Loan> allLoans() { return loans.findAll(); }
    public List<Reservation> reservationsOf(int studentId) { return reservations.find(r -> r.getStudentId() == studentId && r.getStatus() == ReservationStatus.WAITING); }
    public List<Reservation> waitingFor(int bookId) { return reservations.find(r -> r.getBookId() == bookId && r.getStatus() == ReservationStatus.WAITING); }
}
