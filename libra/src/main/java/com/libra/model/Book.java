package com.libra.model;

import java.io.Serializable;
import java.util.Locale;

/** A catalogue title (bibliographic data only). Its physical copies are separate BookCopy records. */
public class Book implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final String isbn;
    private String title;
    private String author;
    private String category;
    private int year;
    private int timesBorrowed;

    public Book(int id, String isbn, String title, String author, String category, int year) {
        this.id = id;
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.category = category;
        this.year = year;
    }

    public void recordBorrow() { timesBorrowed++; }

    public boolean matches(String keyword) {
        String k = keyword.toLowerCase(Locale.ROOT).trim();
        return k.isEmpty() || title.toLowerCase(Locale.ROOT).contains(k)
                || author.toLowerCase(Locale.ROOT).contains(k)
                || isbn.toLowerCase(Locale.ROOT).contains(k)
                || category.toLowerCase(Locale.ROOT).contains(k);
    }

    @Override public int getId() { return id; }
    public String getIsbn() { return isbn; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getCategory() { return category; }
    public int getYear() { return year; }
    public int getTimesBorrowed() { return timesBorrowed; }
}
