package com.libra.service;

import com.libra.exception.NotFoundException;
import com.libra.exception.RuleViolationException;
import com.libra.exception.ValidationException;
import com.libra.model.Fine;
import com.libra.model.FineStatus;
import com.libra.model.Loan;
import com.libra.model.Payment;
import com.libra.model.Permission;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.LibraryClock;
import com.libra.util.LibraryConfig;
import java.util.List;
import java.util.Optional;

/** Fine creation (late return), payments (full or partial) and waivers. */
public class FineService {
    private final Repository<Fine> fines;
    private final Repository<Payment> payments;
    private final NotificationService notifier;
    private final AuditLog audit;
    private final LibraryClock clock;

    public FineService(Repository<Fine> fines, Repository<Payment> payments, NotificationService notifier,
                       AuditLog audit, LibraryClock clock) {
        this.fines = fines;
        this.payments = payments;
        this.notifier = notifier;
        this.audit = audit;
        this.clock = clock;
    }

    /** Called when a book is returned. BDT 10 per day late; returns empty if the book was on time. */
    public synchronized Optional<Fine> createFineIfLate(Loan loan) {
        int days = loan.daysLate(loan.getReturnDate());
        if (days <= 0) return Optional.empty();
        Fine fine = fines.save(new Fine(fines.nextId(), loan.getId(), loan.getStudentId(), days, days * LibraryConfig.FINE_PER_DAY));
        notifier.notifyUser(loan.getStudentId(), "A fine of BDT " + String.format("%.2f", fine.getAmount())
                + " was recorded for a book returned " + days + " day(s) late.");
        audit.log(null, "FINE_CREATED", "fine #" + fine.getId() + " BDT " + fine.getAmount());
        return Optional.of(fine);
    }

    public synchronized Payment pay(User actor, int fineId, double amount, String method) {
        AccessControl.require(actor, Permission.MANAGE_FINES);
        Fine fine = get(fineId);
        if (fine.getBalance() <= 0) throw new RuleViolationException("Fine #" + fineId + " has nothing left to pay.");
        if (amount <= 0 || amount > fine.getBalance() + 0.0001)
            throw new ValidationException("Amount must be between 1 and the balance of BDT " + String.format("%.2f", fine.getBalance()) + ".");
        fine.addPayment(amount);
        fines.save(fine);
        Payment p = payments.save(new Payment(payments.nextId(), fineId, amount, method, clock.now(), actor.getId()));
        notifier.notifyUser(fine.getStudentId(), "Payment of BDT " + String.format("%.2f", amount) + " received for fine #" + fineId + ".");
        audit.log(actor, "FINE_PAYMENT", "fine #" + fineId + " BDT " + amount + " via " + method);
        return p;
    }

    public synchronized void waive(User actor, int fineId, String reason) {
        AccessControl.require(actor, Permission.MANAGE_FINES);
        Fine fine = get(fineId);
        if (fine.getBalance() <= 0) throw new RuleViolationException("Fine #" + fineId + " has nothing left to waive.");
        fine.waive(com.libra.util.Validator.requireText(reason, "Reason"));
        fines.save(fine);
        notifier.notifyUser(fine.getStudentId(), "Fine #" + fineId + " was waived by the library.");
        audit.log(actor, "FINE_WAIVED", "fine #" + fineId + " reason: " + reason);
    }

    public Fine get(int id) { return fines.findById(id).orElseThrow(() -> new NotFoundException("Fine #" + id + " was not found.")); }
    public List<Fine> all() { return fines.findAll(); }
    public List<Fine> forStudent(int studentId) { return fines.find(f -> f.getStudentId() == studentId); }
    public List<Fine> outstanding() { return fines.find(f -> f.getBalance() > 0); }

    public double outstandingFor(int studentId) {
        return forStudent(studentId).stream().mapToDouble(Fine::getBalance).sum();
    }

    public double totalCollected() { return payments.findAll().stream().mapToDouble(Payment::getAmount).sum(); }
    public double totalOutstanding() { return outstanding().stream().mapToDouble(Fine::getBalance).sum(); }
    public double totalBilled() { return fines.findAll().stream().filter(f -> f.getStatus() != FineStatus.WAIVED).mapToDouble(Fine::getAmount).sum(); }
    public List<Payment> payments() { return payments.findAll(); }
}
