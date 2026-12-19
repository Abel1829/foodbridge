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
import com.foodbridge.enums.DonationStatus;
import com.foodbridge.enums.Role;
import com.foodbridge.repository.FoodCategoryRepository;
import com.foodbridge.repository.FoodDonationRepository;
import com.foodbridge.repository.UserRepository;
import com.foodbridge.support.TestDb;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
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

/** Creating, viewing and cancelling listings, against a real PostgreSQL ("foodbridge_test"). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DonationIntegrationTest{

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired FoodCategoryRepository categories;
    @Autowired FoodDonationRepository donations;
    @Autowired PasswordEncoder passwordEncoder;

    private UserRequestPostProcessor donorA;
    private UserRequestPostProcessor donorB;
    private UserRequestPostProcessor receiver;
    private Long categoryId;

    @BeforeEach
    void setUp(){
        TestDb.clean(jdbc);
        saveUser("donor-a@example.com", Role.DONOR, "Bakery A");
        saveUser("donor-b@example.com", Role.DONOR, null);
        saveUser("receiver@example.com", Role.RECEIVER, null);
        donorA = user("donor-a@example.com").roles("DONOR");
        donorB = user("donor-b@example.com").roles("DONOR");
        receiver = user("receiver@example.com").roles("RECEIVER");
        categoryId = categories.findAll().get(0).getId();   // seeded by migration V2
    }

    @AfterEach
    void tearDown(){
        TestDb.clean(jdbc);
    }

    // ---------------------------------------------------------------- helpers

    private void saveUser(String email, Role role, String organization){
        User u = new User("Test " + role, email, passwordEncoder.encode("Passw0rd-test"), role);
        u.setOrganizationName(organization);
        users.save(u);
    }

    private Map<String, Object> validBody(){
        Map<String, Object> b = new HashMap<>();
        b.put("categoryId", categoryId);
        b.put("title", "Fresh bread");
        b.put("description", "Baked this morning");
        b.put("quantity", 10);
        b.put("unit", "loaves");
        b.put("pickupAddress", "Via Roma 1, Pescara");
        b.put("availableUntil", Instant.now().plus(1, ChronoUnit.DAYS).toString());
        b.put("allergenInfo", "Contains gluten");
        return b;
    }

    private ResultActions create(UserRequestPostProcessor who, Map<String, Object> body) throws Exception{
        return mvc.perform(post("/api/donations").with(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private long createdId(UserRequestPostProcessor who) throws Exception{
        String response = create(who, validBody()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private ResultActions cancel(UserRequestPostProcessor who, long id) throws Exception{
        return mvc.perform(patch("/api/donations/" + id + "/cancel").with(who));
    }

    // ---------------------------------------------------------------- create

    @Test
    void create_savesAvailableListing_andHidesDonorContactDetails() throws Exception{
        create(donorA, validBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.title").value("Fresh bread"))
                .andExpect(jsonPath("$.donorName").value("Bakery A"))   // organisation name wins
                .andExpect(jsonPath("$.categoryName").exists())
                .andExpect(jsonPath("$.expired").value(false))
                .andExpect(jsonPath("$.donorEmail").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
        assertThat(donations.count()).isEqualTo(1);
    }

    @Test
    void create_refusesReceivers() throws Exception{
        create(receiver, validBody()).andExpect(status().isForbidden());
        assertThat(donations.count()).isZero();
    }

    @Test
    void create_refusesInvalidQuantity() throws Exception{
        Map<String, Object> zero = validBody();
        zero.put("quantity", 0);
        create(donorA, zero).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.quantity").exists());

        Map<String, Object> negative = validBody();
        negative.put("quantity", -3);
        create(donorA, negative).andExpect(status().isBadRequest());
        assertThat(donations.count()).isZero();
    }

    @Test
    void create_refusesMissingTitleAndMissingAllergenInfo() throws Exception{
        Map<String, Object> b = validBody();
        b.put("title", "  ");
        b.remove("allergenInfo");
        create(donorA, b).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists())
                .andExpect(jsonPath("$.fields.allergenInfo").exists());
    }

    @Test
    void create_refusesDeadlineInThePast() throws Exception{
        Map<String, Object> b = validBody();
        b.put("availableUntil", Instant.now().minus(1, ChronoUnit.HOURS).toString());
        create(donorA, b).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.availableUntil").exists());
    }

    @Test
    void create_refusesUnknownCategory() throws Exception{
        Map<String, Object> b = validBody();
        b.put("categoryId", 999999);
        create(donorA, b).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.categoryId").exists());
    }

    @Test
    void create_refusesCollectionDeadlineAfterExpiry() throws Exception{
        Map<String, Object> b = validBody();
        b.put("availableUntil", Instant.now().plus(2, ChronoUnit.DAYS).toString());
        b.put("expiryOrUseBy", Instant.now().plus(1, ChronoUnit.DAYS).toString());
        create(donorA, b).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.availableUntil").exists());
    }

    // ---------------------------------------------------------------- my listings

    @Test
    void mine_listsOnlyTheCallersListings() throws Exception{
        createdId(donorA);
        createdId(donorA);
        createdId(donorB);

        mvc.perform(get("/api/donations/mine").with(donorA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/donations/mine").with(donorB))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/donations/mine").with(receiver)).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- detail visibility

    @Test
    void detail_receiverSeesAvailableListing() throws Exception{
        long id = createdId(donorA);
        mvc.perform(get("/api/donations/" + id).with(receiver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void detail_receiverGetsNotFoundForCancelledReservedOrExpiredListings() throws Exception{
        long cancelled = createdId(donorA);
        cancel(donorA, cancelled).andExpect(status().isOk());

        long reserved = createdId(donorA);
        jdbc.update("update food_donations set status = 'RESERVED' where id = ?", reserved);

        long expired = createdId(donorA);
        jdbc.update("update food_donations set available_until = now() - interval '1 hour' where id = ?", expired);

        for (long id : new long[] {cancelled, reserved, expired}){
            mvc.perform(get("/api/donations/" + id).with(receiver)).andExpect(status().isNotFound());
        }
        // the owner still sees all of them
        mvc.perform(get("/api/donations/" + cancelled).with(donorA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get("/api/donations/" + expired).with(donorA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expired").value(true));
    }

    @Test
    void detail_unknownIdIsNotFound() throws Exception{
        mvc.perform(get("/api/donations/999999").with(receiver)).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- cancel

    @Test
    void cancel_ownAvailableListing_succeeds() throws Exception{
        long id = createdId(donorA);
        cancel(donorA, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(donations.findById(id).orElseThrow().getStatus()).isEqualTo(DonationStatus.CANCELLED);
    }

    @Test
    void cancel_someoneElsesListing_isForbidden_andChangesNothing() throws Exception{
        long id = createdId(donorA);
        cancel(donorB, id).andExpect(status().isForbidden());
        assertThat(donations.findById(id).orElseThrow().getStatus()).isEqualTo(DonationStatus.AVAILABLE);
    }

    @Test
    void cancel_receiverIsForbidden() throws Exception{
        long id = createdId(donorA);
        cancel(receiver, id).andExpect(status().isForbidden());
    }

    @Test
    void cancel_alreadyCancelledListing_isConflict() throws Exception{
        long id = createdId(donorA);
        cancel(donorA, id).andExpect(status().isOk());
        cancel(donorA, id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void cancel_reservedListing_isConflict_andStaysReserved() throws Exception{
        long id = createdId(donorA);
        jdbc.update("update food_donations set status = 'RESERVED' where id = ?", id);
        cancel(donorA, id).andExpect(status().isConflict());
        assertThat(donations.findById(id).orElseThrow().getStatus()).isEqualTo(DonationStatus.RESERVED);
    }

    @Test
    void cancel_unknownId_isNotFound() throws Exception{
        cancel(donorA, 999999).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- compare-and-set behaviour

    @Test
    void compareAndSet_firstCallWins_secondCallChangesNothing() throws Exception{
        long id = createdId(donorA);
        Long donorId = users.findByEmail("donor-a@example.com").orElseThrow().getId();
        Long otherId = users.findByEmail("donor-b@example.com").orElseThrow().getId();
        Instant now = Instant.now();

        int wrongOwner = donations.transitionIfOwnerAndStatus(id, otherId, DonationStatus.AVAILABLE, DonationStatus.CANCELLED, now);
        int first = donations.transitionIfOwnerAndStatus(id, donorId, DonationStatus.AVAILABLE, DonationStatus.CANCELLED, now);
        int second = donations.transitionIfOwnerAndStatus(id, donorId, DonationStatus.AVAILABLE, DonationStatus.CANCELLED, now);

        assertThat(wrongOwner).isZero();
        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
    }

    /**
     * Two cancels sent at the same moment: exactly one is accepted and one is refused.
     * Note: this checks the outcome. It cannot prove that the two requests truly overlapped inside the database.
     */
    @Test
    void cancel_twiceAtTheSameTime_oneSucceedsOneConflicts() throws Exception{
        long id = createdId(donorA);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Integer> call = () -> {
            go.await();
            return mvc.perform(patch("/api/donations/" + id + "/cancel").with(donorA))
                    .andReturn().getResponse().getStatus();
        };
        try{
            Future<Integer> a = pool.submit(call);
            Future<Integer> b = pool.submit(call);
            go.countDown();
            List<Integer> codes = List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertThat(codes).containsExactlyInAnyOrder(200, 409);
        } finally{
            pool.shutdownNow();
        }
        assertThat(donations.findById(id).orElseThrow().getStatus()).isEqualTo(DonationStatus.CANCELLED);
    }
}
