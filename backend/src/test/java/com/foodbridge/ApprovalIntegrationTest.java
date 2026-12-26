package com.foodbridge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodbridge.entity.User;
import com.foodbridge.enums.Role;
import com.foodbridge.repository.FoodCategoryRepository;
import com.foodbridge.repository.UserRepository;
import com.foodbridge.service.ApprovalHook;
import com.foodbridge.support.TestDb;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Version 6: approving a request with the deliberately naive read-then-write code.
 * The first group checks the normal, one-at-a-time behaviour. The second group makes two approvals arrive together
 * and records what the naive code does. Version 7 keeps these tests and changes the expected result of the second group.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApprovalIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired FoodCategoryRepository categories;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ApprovalHook hook;

    private UserRequestPostProcessor donor;
    private UserRequestPostProcessor otherDonor;
    private UserRequestPostProcessor receiverA;
    private UserRequestPostProcessor receiverB;

    @BeforeEach
    void setUp() {
        hook.reset();
        TestDb.clean(jdbc);
        TestDb.restoreApprovalIndex(jdbc);
        save("Donor One", "donor@example.com", Role.DONOR);
        save("Donor Two", "other-donor@example.com", Role.DONOR);
        save("Receiver A", "receiver-a@example.com", Role.RECEIVER);
        save("Receiver B", "receiver-b@example.com", Role.RECEIVER);
        donor = user("donor@example.com").roles("DONOR");
        otherDonor = user("other-donor@example.com").roles("DONOR");
        receiverA = user("receiver-a@example.com").roles("RECEIVER");
        receiverB = user("receiver-b@example.com").roles("RECEIVER");
    }

    @AfterEach
    void tearDown() {
        hook.reset();
        TestDb.clean(jdbc);
        TestDb.restoreApprovalIndex(jdbc);
    }

    // ---------------------------------------------------------------- helpers

    private void save(String name, String email, Role role) {
        users.save(new User(name, email, passwordEncoder.encode("Passw0rd-test"), role));
    }

    private long createListing() throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("categoryId", categories.findAll().get(0).getId());
        b.put("title", "Fresh bread");
        b.put("quantity", 10);
        b.put("unit", "loaves");
        b.put("pickupAddress", "Via Roma 1");
        b.put("availableUntil", Instant.now().plus(1, ChronoUnit.DAYS).toString());
        b.put("allergenInfo", "Contains gluten");
        String response = mvc.perform(post("/api/donations").with(donor)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private long requestFor(UserRequestPostProcessor who, long donationId) throws Exception {
        String response = mvc.perform(post("/api/donations/" + donationId + "/requests").with(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("message", "please"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private ResultActions approve(UserRequestPostProcessor who, long requestId) throws Exception {
        return mvc.perform(patch("/api/requests/" + requestId + "/approve").with(who));
    }

    private String donationStatus(long donationId) {
        return jdbc.queryForObject("select status from food_donations where id = ?", String.class, donationId);
    }

    private String requestStatus(long requestId) {
        return jdbc.queryForObject("select status from donation_requests where id = ?", String.class, requestId);
    }

    private int countRequests(long donationId, String status) {
        Integer n = jdbc.queryForObject(
                "select count(*) from donation_requests where donation_id = ? and status = ?",
                Integer.class, donationId, status);
        return n == null ? 0 : n;
    }

    /** Makes two approvals pass their checks before either one writes, then lets both go. */
    private List<MvcResult> approveBothAtOnce(long firstRequest, long secondRequest) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);
        hook.install(() -> {
            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException("The two approvals did not meet after their checks", e);
            }
        });
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> one = pool.submit(() -> approve(donor, firstRequest).andReturn());
            Future<MvcResult> two = pool.submit(() -> approve(donor, secondRequest).andReturn());
            return List.of(one.get(30, TimeUnit.SECONDS), two.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
            hook.reset();
        }
    }

    private static List<Integer> statusCodes(List<MvcResult> results) {
        return results.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
    }

    // ---------------------------------------------------------------- one approval at a time

    @Test
    void approve_reservesTheListing_approvesOne_andRejectsTheOthers() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);
        long b = requestFor(receiverB, listing);

        approve(donor, a).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.donationStatus").value("RESERVED"));

        assertThat(donationStatus(listing)).isEqualTo("RESERVED");
        assertThat(requestStatus(a)).isEqualTo("APPROVED");
        assertThat(requestStatus(b)).isEqualTo("REJECTED");
        assertThat(countRequests(listing, "PENDING")).isZero();

        mvc.perform(get("/api/requests/mine").with(receiverA))
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].pickupAddress").value("Via Roma 1"));
        mvc.perform(get("/api/requests/mine").with(receiverB))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].pickupAddress").doesNotExist());
    }

    @Test
    void approve_byAnotherDonor_isForbidden_andChangesNothing() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);

        approve(otherDonor, a).andExpect(status().isForbidden());

        assertThat(requestStatus(a)).isEqualTo("PENDING");
        assertThat(donationStatus(listing)).isEqualTo("AVAILABLE");
    }

    @Test
    void approve_byAReceiver_isForbidden() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);

        approve(receiverA, a).andExpect(status().isForbidden());

        assertThat(requestStatus(a)).isEqualTo("PENDING");
    }

    @Test
    void approve_unknownRequest_isNotFound() throws Exception {
        approve(donor, 999999).andExpect(status().isNotFound());
    }

    @Test
    void approve_sameRequestTwice_secondIsConflict() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);

        approve(donor, a).andExpect(status().isOk());
        approve(donor, a).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void approve_anotherRequestOnAReservedListing_isConflict() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);
        long b = requestFor(receiverB, listing);

        approve(donor, a).andExpect(status().isOk());
        approve(donor, b).andExpect(status().isConflict());

        assertThat(requestStatus(b)).isEqualTo("REJECTED");
        assertThat(countRequests(listing, "APPROVED")).isEqualTo(1);
    }

    @Test
    void approve_afterTheDeadline_isConflict() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);
        jdbc.update("update food_donations set available_until = now() - interval '1 hour' where id = ?", listing);

        approve(donor, a).andExpect(status().isConflict());

        assertThat(requestStatus(a)).isEqualTo("PENDING");
    }

    @Test
    void donorSeesTheRequestsOfOwnListing_othersDoNot() throws Exception {
        long listing = createListing();
        requestFor(receiverA, listing);
        requestFor(receiverB, listing);

        mvc.perform(get("/api/donations/" + listing + "/requests").with(donor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].receiverName").value("Receiver A"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].receiverEmail").doesNotExist());
        mvc.perform(get("/api/donations/" + listing + "/requests").with(otherDonor))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/donations/" + listing + "/requests").with(receiverA))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- two approvals at the same time (naive code)

    /**
     * Both approvals pass the check (the listing is AVAILABLE, both requests are PENDING) and only then write.
     * The unique index one_approval_per_donation refuses the second APPROVED row, so the data stays valid,
     * but the loser is stopped by a database error (code CONFLICT), not by the application's own check.
     */
    @Test
    void naiveApproval_twoAtOnce_onlyTheDatabaseIndexStopsTheSecond() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);
        long b = requestFor(receiverB, listing);

        List<MvcResult> results = approveBothAtOnce(a, b);

        assertThat(statusCodes(results)).containsExactly(200, 409);
        MvcResult loser = results.stream().filter(r -> r.getResponse().getStatus() == 409).findFirst().orElseThrow();
        String code = JsonPath.read(loser.getResponse().getContentAsString(), "$.code");
        assertThat(code).isEqualTo("CONFLICT");   // the database safety net, not INVALID_STATE
        assertThat(countRequests(listing, "APPROVED")).isEqualTo(1);
        assertThat(countRequests(listing, "PENDING")).isZero();
        assertThat(donationStatus(listing)).isEqualTo("RESERVED");
    }

    /**
     * The same race with the database index removed (test database only, restored afterwards).
     * This shows what the application code alone does: BOTH approvals succeed and two requests are APPROVED.
     * This test records a DEFECT of the naive code. Version 7 turns the expected result around.
     */
    @Test
    void naiveApproval_twoAtOnce_withoutTheIndex_approvesBoth() throws Exception {
        long listing = createListing();
        long a = requestFor(receiverA, listing);
        long b = requestFor(receiverB, listing);

        jdbc.execute("DROP INDEX one_approval_per_donation");
        try {
            List<MvcResult> results = approveBothAtOnce(a, b);

            assertThat(statusCodes(results)).containsExactly(200, 200);
            assertThat(countRequests(listing, "APPROVED")).isEqualTo(2);   // the invariant is broken
        } finally {
            TestDb.clean(jdbc);
            TestDb.restoreApprovalIndex(jdbc);
        }
    }
}
