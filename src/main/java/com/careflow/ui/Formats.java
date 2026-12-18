package com.careflow.ui;

import com.careflow.common.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Consistent date, time and duration formatting for the UI. */
public final class Formats {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);

    private Formats() {
    }

    public static String date(LocalDate date) {
        return date == null ? "-" : date.format(DATE);
    }

    public static String shortDate(LocalDate date) {
        return date == null ? "-" : date.format(SHORT_DATE);
    }

    public static String longDate(LocalDate date) {
        return date == null ? "-" : date.format(LONG_DATE);
    }

    public static String time(LocalTime time) {
        return time == null ? "-" : time.format(TIME);
    }

    public static String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "-" : dateTime.format(DATE_TIME);
    }

    /** "just now", "5 min ago", "3 h ago", "2 d ago". */
    public static String ago(LocalDateTime then, LocalDateTime now) {
        long minutes = Math.max(0, Duration.between(then, now).toMinutes());
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + " min ago";
        }
        if (minutes < 60 * 24) {
            return (minutes / 60) + " h ago";
        }
        return (minutes / (60 * 24)) + " d ago";
    }

    /** "12 min" or "1 h 05 min". */
    public static String minutes(long minutes) {
        if (minutes < 60) {
            return minutes + " min";
        }
        return (minutes / 60) + " h " + String.format("%02d", minutes % 60) + " min";
    }

    /** "EGP 31.9k" for large amounts, the full amount otherwise. */
    public static String compactMoney(BigDecimal amount) {
        double value = amount == null ? 0 : amount.doubleValue();
        if (Math.abs(value) >= 1_000_000) {
            return Money.CURRENCY + " " + String.format(Locale.ENGLISH, "%.1fM", value / 1_000_000);
        }
        if (Math.abs(value) >= 10_000) {
            return Money.CURRENCY + " " + String.format(Locale.ENGLISH, "%.1fk", value / 1_000);
        }
        return Money.format(amount);
    }

    public static String percent(double fraction) {
        return Math.round(fraction * 100) + "%";
    }
}
