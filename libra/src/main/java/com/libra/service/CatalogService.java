package com.libra.service;

import com.libra.exception.NotFoundException;
import com.libra.exception.RuleViolationException;
import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.CopyStatus;
import com.libra.model.Loan;
import com.libra.model.Permission;
import com.libra.model.User;
import com.libra.repository.Repository;
import com.libra.util.Validator;
import java.util.Comparator;
import java.util.List;

/** Book catalogue and physical-copy inventory: search, add titles and copies, mark copies lost or damaged. */
public class CatalogService implements Searchable<Book> {
    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Loan> loans;
    private final AuditLog audit;

    public CatalogService(Repository<Book> books, Repository<BookCopy> copies, Repository<Loan> loans, AuditLog audit) {
        this.books = books;
        this.copies = copies;
        this.loans = loans;
        this.audit = audit;
    }

    @Override
    public List<Book> search(String keyword) { return find(keyword, null, false); }

    /** Combined filter using streams: keyword, optional category, optional "available only". */
    public List<Book> find(String keyword, String category, boolean availableOnly) {
        String k = keyword == null ? "" : keyword;
        return books.findAll().stream()
                .filter(b -> b.matches(k))
                .filter(b -> category == null || category.isBlank() || b.getCategory().equalsIgnoreCase(category))
                .filter(b -> !availableOnly || availableCopies(b.getId()) > 0)
                .sorted(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<String> categories() {
        return books.findAll().stream().map(Book::getCategory).distinct().sorted().toList();
    }

    public Book getBook(int id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book #" + id + " was not found."));
    }

    public int availableCopies(int bookId) { return copies.find(c -> c.getBookId() == bookId && c.isAvailable()).size(); }
    public int totalCopies(int bookId) { return copies.find(c -> c.getBookId() == bookId).size(); }
    public List<BookCopy> copiesOf(int bookId) { getBook(bookId); return copies.find(c -> c.getBookId() == bookId); }

    public synchronized Book addBook(User actor, String isbn, String title, String author, String category, int year, int numberOfCopies) {
        AccessControl.require(actor, Permission.MANAGE_BOOKS);
        String i = Validator.requireText(isbn, "ISBN");
        String t = Validator.requireText(title, "Title");
        String a = Validator.requireText(author, "Author");
        String c = Validator.requireText(category, "Category");
        Validator.requirePositive(numberOfCopies, "Number of copies");
        if (year < 1000 || year > 2100) throw new ValidationException("Publication year is not valid.");
        if (!books.find(b -> b.getIsbn().equalsIgnoreCase(i)).isEmpty())
            throw new ValidationException("A book with ISBN " + i + " already exists. Add copies to it instead.");
        Book book = books.save(new Book(books.nextId(), i, t, a, c, year));
        createCopies(book.getId(), numberOfCopies);
        audit.log(actor, "ADD_BOOK", t + " x" + numberOfCopies);
        return book;
    }

    public synchronized Book addCopies(User actor, int bookId, int numberOfCopies) {
        AccessControl.require(actor, Permission.MANAGE_BOOKS);
        Validator.requirePositive(numberOfCopies, "Number of copies");
        Book book = getBook(bookId);
        createCopies(bookId, numberOfCopies);
        audit.log(actor, "ADD_COPIES", book.getTitle() + " +" + numberOfCopies);
        return book;
    }

    /** Lets staff withdraw a copy (lost / damaged) or put it back on the shelf. Issued copies must be returned first. */
    public synchronized BookCopy setCopyStatus(User actor, int copyId, CopyStatus status) {
        AccessControl.require(actor, Permission.MANAGE_BOOKS);
        BookCopy copy = copies.findById(copyId).orElseThrow(() -> new NotFoundException("Copy #" + copyId + " was not found."));
        if (status == CopyStatus.ISSUED) throw new ValidationException("A copy becomes ISSUED only when it is lent to a student.");
        if (copy.getStatus() == CopyStatus.ISSUED) throw new RuleViolationException("Copy " + copy.getBarcode() + " is out on loan. Return it first.");
        copy.setStatus(status);
        copies.save(copy);
        audit.log(actor, "COPY_STATUS", copy.getBarcode() + " -> " + status);
        return copy;
    }

    public synchronized void removeBook(User actor, int bookId) {
        AccessControl.require(actor, Permission.MANAGE_BOOKS);
        Book book = getBook(bookId);
        boolean inUse = !loans.find(l -> l.isActive() && l.getBookId() == bookId).isEmpty();
        if (inUse) throw new RuleViolationException("\"" + book.getTitle() + "\" has copies on loan and cannot be removed.");
        copies.find(c -> c.getBookId() == bookId).forEach(c -> copies.delete(c.getId()));
        books.delete(bookId);
        audit.log(actor, "REMOVE_BOOK", book.getTitle());
    }

    private void createCopies(int bookId, int count) {
        for (int i = 0; i < count; i++) {
            int id = copies.nextId();
            copies.save(new BookCopy(id, bookId, String.format("C%05d", id)));
        }
    }
}
