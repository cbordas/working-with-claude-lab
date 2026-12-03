package com.marlowefinch.ops;

import java.time.Clock;
import java.time.LocalDate;

/**
 * A closed date range for the query endpoints.
 *
 * Both bounds default to "the last 30 days ending today". {@link #resolve} validates the
 * request parameters (ISO dates, {@code from} on or before {@code to}, at most 366 days)
 * via {@link QueryParams} and throws {@link InvalidParametersException}, which the API
 * answers with a 400. The constructor itself does not validate, so code and tests can
 * still build any range directly. See TODO-232.
 */
public record DateRange(LocalDate from, LocalDate to) {

    public static final int DEFAULT_DAYS = 30;

    public static DateRange resolve(String from, String to, Clock clock) {
        QueryParams params = new QueryParams();
        DateRange range = params.dateRange(from, to, clock);
        params.throwIfInvalid();
        return range;
    }
}
