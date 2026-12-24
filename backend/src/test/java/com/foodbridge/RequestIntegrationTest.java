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
import com.foodbridge.support.TestDb;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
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
import org.springframework.test.web.servlet.ResultActions;

/** Receivers sending requests, and what happens to waiting requests when a listing is cancelled. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RequestIntegrationTest{

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired FoodCategoryRepository categories;
    @Autowired PasswordEncoder passwordEncoder;

    private UserRequestPostProcessor donor;
    private UserRequestPostProcessor receiverA;
    private UserRequestPostProcessor receiverB;

    @BeforeEach
    void setUp(){
        TestDb.clean(jdbc);
        save("donor@example.com", Role.DONOR);
        save("receiver-a@example.com", Role.RECEIVER);
        save("receiver-b@example.com", Role.RECEIVER);
        donor = user("donor@example.com").roles("DONOR");
        receiverA = user("receiver-a@example.com").roles("RECEIVER");
        receiverB = user("receiver-b@example.com").roles("RECEIVER");
    }

    @AfterEach
    void tearDown(){
        TestDb.clean(jdbc);
    }

    private void save(String email, Role role){
        users.save(new User("Test " + role, email, passwordEncoder.encode("Passw0rd-test"), role));
    }

    private long createListing() throws Exception{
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

    private ResultActions request(UserRequestPostProcessor who, long donationId, String message) throws Exception{
        return mvc.perform(post("/api/donations/" + donationId + "/requests").with(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("message", message))));
    }

    private int countRequests(long donationId, String status){
        Integer n = jdbc.queryForObject(
                "select count(*) from donation_requests where donation_id = ? and status = ?",
                Integer.class, donationId, status);
        return n == null ? 0 : n;
    }

    // ---------------------------------------------------------------- sending a request

    @Test
    void request_createsPendingRequest_linkedToTheReceiver() throws Exception{
        long id = createListing();
        request(receiverA, id, "We can collect at 5 pm")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.donationId").value(id))
                .andExpect(jsonPath("$.donationTitle").value("Fresh bread"))
                .andExpect(jsonPath("$.message").value("We can collect at 5 pm"));

        mvc.perform(get("/api/requests/mine").with(receiverA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/requests/mine").with(receiverB))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void request_twoReceiversCanBothRequestTheSameListing() throws Exception{
        long id = createListing();
        request(receiverA, id, "A").andExpect(status().isCreated());
        request(receiverB, id, "B").andExpect(status().isCreated());
        assertThat(countRequests(id, "PENDING")).isEqualTo(2);
    }

    @Test
    void request_donorIsRefused() throws Exception{
        long id = createListing();
        request(donor, id, "mine").andExpect(status().isForbidden());
        assertThat(countRequests(id, "PENDING")).isZero();
    }

    @Test
    void request_sameReceiverTwice_isConflict() throws Exception{
        long id = createListing();
        request(receiverA, id, "first").andExpect(status().isCreated());
        request(receiverA, id, "second").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        assertThat(countRequests(id, "PENDING")).isEqualTo(1);
    }

    @Test
    void request_canBeSentAgainAfterARejection() throws Exception{
        long id = createListing();
        request(receiverA, id, "first").andExpect(status().isCreated());
        jdbc.update("update donation_requests set status = 'REJECTED' where donation_id = ?", id);
        request(receiverA, id, "again").andExpect(status().isCreated());
    }

    @Test
    void request_refusedWhenListingIsCancelledReservedOrExpired() throws Exception{
        long cancelled = createListing();
        mvc.perform(patch("/api/donations/" + cancelled + "/cancel").with(donor)).andExpect(status().isOk());
        long reserved = createListing();
        jdbc.update("update food_donations set status = 'RESERVED' where id = ?", reserved);
        long expired = createListing();
        jdbc.update("update food_donations set available_until = now() - interval '1 hour' where id = ?", expired);

        for (long id : new long[] {cancelled, reserved, expired}){
            request(receiverA, id, "please").andExpect(status().isConflict());
        }
    }

    @Test
    void request_unknownListing_isNotFound() throws Exception{
        request(receiverA, 999999, "please").andExpect(status().isNotFound());
    }

    @Test
    void request_refusesTooLongMessage() throws Exception{
        long id = createListing();
        request(receiverA, id, "x".repeat(1001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.message").exists());
    }

    // ---------------------------------------------------------------- cancel interacts with requests

    @Test
    void cancellingAListing_rejectsItsPendingRequests() throws Exception{
        long id = createListing();
        request(receiverA, id, "A").andExpect(status().isCreated());
        request(receiverB, id, "B").andExpect(status().isCreated());

        mvc.perform(patch("/api/donations/" + id + "/cancel").with(donor)).andExpect(status().isOk());

        assertThat(countRequests(id, "PENDING")).isZero();
        assertThat(countRequests(id, "REJECTED")).isEqualTo(2);
        mvc.perform(get("/api/requests/mine").with(receiverA))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].donationStatus").value("CANCELLED"));
    }

    /**
     * A request and a cancellation at the same moment, repeated 20 times. Whatever the order, a cancelled listing
     * must never be left with a PENDING request. This checks the outcome; it cannot prove that every pair truly
     * overlapped inside the database.
     */
    @Test
    void requestRacingCancel_neverLeavesAPendingRequestOnACancelledListing() throws Exception{
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 20; i++) {
                long id = createListing();
                CountDownLatch go = new CountDownLatch(1);
                Future<Integer> requestStatus = pool.submit(() -> {
                    go.await();
                    return request(receiverA, id, "race").andReturn().getResponse().getStatus();
                });
                Future<Integer> cancelStatus = pool.submit(() -> {
                    go.await();
                    return mvc.perform(patch("/api/donations/" + id + "/cancel").with(donor))
                            .andReturn().getResponse().getStatus();
                });
                go.countDown();
                int req = requestStatus.get(15, TimeUnit.SECONDS);
                int can = cancelStatus.get(15, TimeUnit.SECONDS);

                assertThat(can).as("cancel, round %d", i).isEqualTo(200);
                assertThat(req).as("request, round %d", i).isIn(201, 409);
                assertThat(countRequests(id, "PENDING")).as("pending requests, round %d", i).isZero();
            }
        } finally{
            pool.shutdownNow();
        }
    }
}
