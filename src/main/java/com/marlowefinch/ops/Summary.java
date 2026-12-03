package com.marlowefinch.ops;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The one-line stand-up summary for a date range: the four KPIs plus the carrier with the
 * lowest on-time rate and the ticket category with the most tickets opened. The two names
 * are null when the range has no deliveries or no tickets. See TODO-233.
 */
public record Summary(
        LocalDate from,
        LocalDate to,
        Double onTimeRate,
        long openTickets,
        BigDecimal revenue,
        long orders,
        String worstCarrier,
        String busiestTicketCategory) {
}
