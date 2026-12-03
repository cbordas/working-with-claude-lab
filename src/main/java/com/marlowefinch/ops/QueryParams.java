package com.marlowefinch.ops;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parses and checks the query parameters shared by the {@code /api} endpoints
 * ({@code from}, {@code to}, {@code limit}). Problems are collected rather than thrown
 * one at a time, so a single request can report all of them; call
 * {@link #throwIfInvalid()} once every parameter has been read. See TODO-232.
 */
final class QueryParams {

    static final int MAX_RANGE_DAYS = 366;
    static final int MIN_LIMIT = 1;
    static final int MAX_LIMIT = 500;

    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private final List<String> errors = new ArrayList<>();

    /** Resolves {@code from}/{@code to} with the 30-day default; returns null if invalid. */
    DateRange dateRange(String from, String to, Clock clock) {
        LocalDate today = LocalDate.now(clock);
        LocalDate end = isBlank(to) ? today : parseDate("to", to);
        LocalDate start = isBlank(from) ? today.minusDays(DateRange.DEFAULT_DAYS) : parseDate("from", from);
        if (start == null || end == null) {
            return null;
        }
        if (start.isAfter(end)) {
            errors.add("from must be on or before to");
            return null;
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            errors.add("range must span at most " + MAX_RANGE_DAYS + " days");
            return null;
        }
        return new DateRange(start, end);
    }

    /** Parses {@code limit}, falling back to {@code defaultLimit} when absent. */
    int limit(String limit, int defaultLimit) {
        if (isBlank(limit)) {
            return defaultLimit;
        }
        try {
            int value = Integer.parseInt(limit);
            if (value >= MIN_LIMIT && value <= MAX_LIMIT) {
                return value;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        errors.add("limit must be an integer between " + MIN_LIMIT + " and " + MAX_LIMIT);
        return defaultLimit;
    }

    /** Throws {@link InvalidParametersException} if any check above failed. */
    void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new InvalidParametersException(errors);
        }
    }

    private LocalDate parseDate(String name, String value) {
        if (ISO_DATE.matcher(value).matches()) {
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException e) {
                // e.g. 2026-02-30; reported below
            }
        }
        errors.add(name + " must be an ISO date (YYYY-MM-DD)");
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
