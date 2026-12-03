package com.marlowefinch.ops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The JSON API through MockMvc, plus one real HTTP call to observe the error path. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DashboardControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TestRestTemplate http;

    @Test
    void healthReportsUpAndTheFixedToday() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.today").value("2026-09-21"));
    }

    @Test
    void kpisDefaultToTheLast30DaysEndingToday() throws Exception {
        mvc.perform(get("/api/kpis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"))
                .andExpect(jsonPath("$.onTimeRate").value(0.937))
                .andExpect(jsonPath("$.openTickets").value(114))
                .andExpect(jsonPath("$.revenue").value(360095.5))
                .andExpect(jsonPath("$.orders").value(624));
    }

    @Test
    void kpisAcceptAnExplicitRange() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-07-01").param("to", "2026-07-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-07-01"))
                .andExpect(jsonPath("$.to").value("2026-07-31"))
                .andExpect(jsonPath("$.orders").value(679))
                .andExpect(jsonPath("$.revenue").value(480209.5));
    }

    @Test
    void onTimeReturnsOneRowPerCarrier() throws Exception {
        mvc.perform(get("/api/deliveries/on-time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[1].carrier").value("Kessler Logistics"))
                .andExpect(jsonPath("$[1].delivered").value(265))
                .andExpect(jsonPath("$[1].onTime").value(238))
                .andExpect(jsonPath("$[1].rate").value(0.8981));
    }

    @Test
    void lateReturnsOrderCarrierDatesAndDaysLateAndRespectsTheLimit() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2026-09-14").param("to", "2026-09-21").param("limit", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].orderRef").isString())
                .andExpect(jsonPath("$[0].carrier").isString())
                .andExpect(jsonPath("$[0].promisedDate").isString())
                .andExpect(jsonPath("$[0].deliveredDate").isString())
                .andExpect(jsonPath("$[0].daysLate").isNumber());
    }

    /** Previously returned 200 []; TODO-232 AC-2 makes from-after-to a 400. */
    @Test
    void lateWithFromAfterToIsRejected() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2026-09-21").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value("from must be on or before to"));
    }

    @Test
    void ticketsByCategoryReturnsOpenAndTotalPerCategory() throws Exception {
        mvc.perform(get("/api/tickets/by-category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].category").value("Delivery delay"))
                .andExpect(jsonPath("$[0].open").value(41))
                .andExpect(jsonPath("$[0].total").value(90));
    }

    @Test
    void vendorsIncludeDaysUntilContractEndAndTheNoticeWindowFlag() throws Exception {
        mvc.perform(get("/api/vendors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].name").value("Volta Parts GmbH"))
                .andExpect(jsonPath("$[0].contractEnd").value("2026-10-15"))
                .andExpect(jsonPath("$[0].noticeDays").value(30))
                .andExpect(jsonPath("$[0].daysUntilContractEnd").value(24))
                .andExpect(jsonPath("$[0].inNoticeWindow").value(true))
                .andExpect(jsonPath("$[7].inNoticeWindow").value(false));
    }

    /**
     * Previously documented a 500 for a malformed date. TODO-232: a malformed date is a 400
     * with an errors list. A real HTTP call is kept so the full error rendering is exercised.
     */
    @Test
    void malformedFromProducesA400WithAnErrorsList() {
        ResponseEntity<String> response = http.getForEntity("/api/kpis?from=next-tuesday", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .isEqualToIgnoringWhitespace("{\"errors\":[\"from must be an ISO date (YYYY-MM-DD)\"]}");
    }

    // ---- TODO-232: query parameter validation ----

    private static final String FROM_BAD = "from must be an ISO date (YYYY-MM-DD)";
    private static final String TO_BAD = "to must be an ISO date (YYYY-MM-DD)";
    private static final String ORDER_BAD = "from must be on or before to";
    private static final String SPAN_BAD = "range must span at most 366 days";
    private static final String LIMIT_BAD = "limit must be an integer between 1 and 500";

    @ParameterizedTest
    @ValueSource(strings = {"next-tuesday", "2026-9-1", "2026/09/01", "20260901", "2026-02-30", "2026-13-01"})
    void malformedFromIsRejected(String from) throws Exception {
        mvc.perform(get("/api/kpis").param("from", from).param("to", "2026-09-21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value(FROM_BAD));
    }

    @Test
    void malformedToIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("to", "tomorrow"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value(TO_BAD));
    }

    @Test
    void fromAfterToIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-09-02").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value(ORDER_BAD));
    }

    @Test
    void fromEqualToIsAccepted() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-09-01").param("to", "2026-09-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09-01"))
                .andExpect(jsonPath("$.to").value("2026-09-01"));
    }

    @Test
    void a367DayRangeIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2025-09-19").param("to", "2026-09-21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value(SPAN_BAD));
    }

    @Test
    void a366DayRangeIsAccepted() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2025-09-20").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2025-09-20"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    @Test
    void blankParametersFallBackToTheDefaults() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "").param("to", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "501", "-1", "99999999", "abc", "2.5"})
    void outOfRangeOrNonIntegerLimitIsRejected(String limit) throws Exception {
        mvc.perform(get("/api/deliveries/late").param("limit", limit))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0]").value(LIMIT_BAD));
    }

    @Test
    void nonIntegerLimitGetsTheTicketBodyShapeOverRealHttp() {
        ResponseEntity<String> response = http.getForEntity("/api/deliveries/late?limit=abc", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualToIgnoringWhitespace("{\"errors\":[\"" + LIMIT_BAD + "\"]}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "500"})
    void limitAtTheBoundsIsAccepted(String limit) throws Exception {
        mvc.perform(get("/api/deliveries/late").param("limit", limit))
                .andExpect(status().isOk());
    }

    @Test
    void missingLimitDefaultsTo20() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2025-09-21").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(20)));
    }

    @Test
    void severalProblemsProduceSeveralEntries() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "next-tuesday").param("to", "2026-02-30").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors", containsInAnyOrder(FROM_BAD, TO_BAD, LIMIT_BAD)));
    }

    @Test
    void validRequestStillWorksOnEveryEndpoint() throws Exception {
        for (String path : DATE_ENDPOINTS) {
            mvc.perform(get(path).param("from", "2026-09-01").param("to", "2026-09-21"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/deliveries/late").param("from", "2026-09-01").param("to", "2026-09-21").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
    }

    private static final String[] DATE_ENDPOINTS = {
            "/api/kpis", "/api/deliveries/on-time", "/api/deliveries/late", "/api/tickets/by-category"};

    @ParameterizedTest
    @ValueSource(strings = {"/api/kpis", "/api/deliveries/on-time", "/api/deliveries/late", "/api/tickets/by-category"})
    void dateRulesApplyToEveryEndpoint(String path) throws Exception {
        mvc.perform(get(path).param("from", "next-tuesday"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(FROM_BAD));
        mvc.perform(get(path).param("from", "2026-09-21").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(ORDER_BAD));
        mvc.perform(get(path).param("from", "2025-09-19").param("to", "2026-09-21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value(SPAN_BAD));
        mvc.perform(get(path).param("from", "bad").param("to", "worse"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", containsInAnyOrder(FROM_BAD, TO_BAD)));
    }
}
