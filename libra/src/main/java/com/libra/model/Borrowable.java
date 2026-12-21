package com.libra.model;

/** Behaviour of an item that can be lent out and returned. */
public interface Borrowable {
    boolean isAvailable();
    void checkOut();
    void checkIn();
}
