package com.libra.util;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The system's notion of "today". Services never call LocalDate.now() directly; they ask this clock.
 * That lets an administrator (or a test) move time forward to demonstrate overdue books and fines.
 */
public class LibraryClock {
    private volatile int offsetDays = 0;

    public LocalDate today() { return LocalDate.now().plusDays(offsetDays); }
    public LocalDateTime now() { return LocalDateTime.now().plusDays(offsetDays); }
    public void advanceDays(int days) { offsetDays += days; }
    public void reset() { offsetDays = 0; }
    public int getOffsetDays() { return offsetDays; }
}
