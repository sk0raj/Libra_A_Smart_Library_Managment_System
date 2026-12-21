package com.libra.service;

import com.libra.model.Book;
import com.libra.model.BookCopy;
import com.libra.model.Loan;
import com.libra.repository.Repository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rule-based suggestions (no AI needed, easy to explain).
 * score = 3 x (books the student read by the same author) + 2 x (books read in the same category) + 0.5 x popularity.
 */
public class RecommendationService {
    public record Recommendation(Book book, double score, String reason) { }

    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Loan> loans;

    public RecommendationService(Repository<Book> books, Repository<BookCopy> copies, Repository<Loan> loans) {
        this.books = books;
        this.copies = copies;
        this.loans = loans;
    }

    public List<Recommendation> recommend(int studentId, int limit) {
        List<Loan> history = loans.find(l -> l.getStudentId() == studentId);
        Set<Integer> readIds = new HashSet<>();
        for (Loan l : history) readIds.add(l.getBookId());
        List<Book> read = history.stream().map(l -> books.findById(l.getBookId()).orElse(null)).filter(b -> b != null).toList();
        Set<Integer> onShelf = copies.find(BookCopy::isAvailable).stream().map(BookCopy::getBookId).collect(Collectors.toSet());
        Map<String, Long> byAuthor = read.stream().collect(Collectors.groupingBy(Book::getAuthor, Collectors.counting()));
        Map<String, Long> byCategory = read.stream().collect(Collectors.groupingBy(Book::getCategory, Collectors.counting()));

        return books.findAll().stream()
                .filter(b -> onShelf.contains(b.getId()))
                .filter(b -> !readIds.contains(b.getId()))
                .map(b -> {
                    long a = byAuthor.getOrDefault(b.getAuthor(), 0L);
                    long c = byCategory.getOrDefault(b.getCategory(), 0L);
                    double score = 3.0 * a + 2.0 * c + 0.5 * b.getTimesBorrowed();
                    String reason = a > 0 ? "You have read this author before"
                            : c > 0 ? "Matches your interest in " + b.getCategory()
                            : "Popular with other students";
                    return new Recommendation(b, score, reason);
                })
                .sorted(Comparator.comparingDouble(Recommendation::score).reversed()
                        .thenComparing(r -> r.book().getTitle()))
                .limit(limit)
                .toList();
    }
}
