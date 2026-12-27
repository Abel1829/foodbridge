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
import com.foodbridge.repository.UserRepository;
import com.foodbridge.support.TestDb;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Registration, login, sessions and role rules, tested against a real PostgreSQL (database "foodbridge_test").
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    private static final String PASSWORD = "Passw0rd-test";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void cleanUsers() {
        TestDb.clean(jdbc);
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions register(String email, String password, String role) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("fullName", "Test Person");
        body.put("email", email);
        body.put("password", password);
        body.put("role", role);
        return mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))));
    }

    private MockHttpSession loginSession(String email) throws Exception {
        MvcResult result = login(email, PASSWORD).andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    // ---------------------------------------------------------------- registration

    @Test
    void register_storesHashedPasswordAndLowercaseEmail() throws Exception {
        register("New.Donor@Example.COM", PASSWORD, "DONOR")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.donor@example.com"))
                .andExpect(jsonPath("$.role").value("DONOR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User saved = users.findByEmail("new.donor@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(saved.getPasswordHash()).startsWith("$2");           // BCrypt
        assertThat(passwordEncoder.matches(PASSWORD, saved.getPasswordHash())).isTrue();
    }

    @Test
    void register_refusesDuplicateEmailIgnoringCase() throws Exception {
        register("same@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());
        register("SAME@example.com", PASSWORD, "RECEIVER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void register_refusesShortPasswordAndBadEmail() throws Exception {
        register("ok@example.com", "short", "DONOR")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.password").exists());
        register("not-an-email", PASSWORD, "DONOR")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists());
        assertThat(users.count()).isZero();
    }

    @Test
    void register_refusesEmailWithSurroundingSpaces() throws Exception {
        register("  spaced@example.com ", PASSWORD, "DONOR")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists());
        assertThat(users.count()).isZero();
    }

    @Test
    void register_refusesAdminAndMissingRole() throws Exception {
        register("admin@example.com", PASSWORD, "ADMIN").andExpect(status().isBadRequest());
        register("norole@example.com", PASSWORD, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.role").exists());
        assertThat(users.count()).isZero();
    }

    // ---------------------------------------------------------------- login and sessions

    @Test
    void login_createsSession_andMeReturnsTheUser() throws Exception {
        register("donor@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());
        MockHttpSession session = loginSession("Donor@Example.com");   // case does not matter

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("donor@example.com"))
                .andExpect(jsonPath("$.role").value("DONOR"));
    }

    @Test
    void login_failsWithTheSameMessageForWrongPasswordAndUnknownEmail() throws Exception {
        register("donor@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());

        login("donor@example.com", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
        login("nobody@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void login_failsForDeactivatedAccount() throws Exception {
        register("gone@example.com", PASSWORD, "RECEIVER").andExpect(status().isCreated());
        User user = users.findByEmail("gone@example.com").orElseThrow();
        user.setActive(false);
        users.save(user);

        login("gone@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void me_requiresLogin() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_endsTheSession() throws Exception {
        register("donor@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());
        MockHttpSession session = loginSession("donor@example.com");

        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- role separation

    /**
     * Passing security means "not 401 and not 403". The users in these tests are saved in the database first,
     * because the routes now run real code, and that code answers 401 for a user that does not exist.
     */
    private static void assertPassesSecurity(MvcResult result) {
        assertThat(result.getResponse().getStatus()).isNotIn(401, 403);
    }

    @Test
    void donorRoutes_areRefusedToReceivers_andOpenToDonors() throws Exception {
        register("receiver@example.com", PASSWORD, "RECEIVER").andExpect(status().isCreated());
        register("donor@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());
        var receiver = user("receiver@example.com").roles("RECEIVER");
        var donor = user("donor@example.com").roles("DONOR");

        mvc.perform(post("/api/donations").with(receiver)).andExpect(status().isForbidden());
        mvc.perform(get("/api/donations/mine").with(receiver)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/requests/1/approve").with(receiver)).andExpect(status().isForbidden());

        assertPassesSecurity(mvc.perform(post("/api/donations").with(donor)).andReturn());
        assertPassesSecurity(mvc.perform(patch("/api/requests/1/approve").with(donor)).andReturn());
    }

    @Test
    void receiverRoutes_areRefusedToDonors_andOpenToReceivers() throws Exception {
        register("receiver@example.com", PASSWORD, "RECEIVER").andExpect(status().isCreated());
        register("donor@example.com", PASSWORD, "DONOR").andExpect(status().isCreated());
        var receiver = user("receiver@example.com").roles("RECEIVER");
        var donor = user("donor@example.com").roles("DONOR");

        mvc.perform(post("/api/donations/1/requests").with(donor)).andExpect(status().isForbidden());
        mvc.perform(get("/api/requests/mine").with(donor)).andExpect(status().isForbidden());

        assertPassesSecurity(mvc.perform(post("/api/donations/1/requests").with(receiver)).andReturn());
        assertPassesSecurity(mvc.perform(get("/api/requests/mine").with(receiver)).andReturn());
    }

    @Test
    void protectedRoutes_answer401WhenNotLoggedIn() throws Exception {
        mvc.perform(get("/api/donations")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/donations")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthCheck_isPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
