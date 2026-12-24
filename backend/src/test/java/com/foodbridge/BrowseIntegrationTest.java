package com.foodbridge;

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
import java.util.List;
import java.util.Map;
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

/** Browsing available listings: what is shown, filters, order and paging. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BrowseIntegrationTest{

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired FoodCategoryRepository categories;
    @Autowired PasswordEncoder passwordEncoder;

    private UserRequestPostProcessor donor;
    private UserRequestPostProcessor receiver;
    private Long categoryOne;
    private Long categoryTwo;

    @BeforeEach
    void setUp(){
        TestDb.clean(jdbc);
        users.save(new User("Donor", "donor@example.com", passwordEncoder.encode("Passw0rd-test"), Role.DONOR));
        users.save(new User("Receiver", "receiver@example.com", passwordEncoder.encode("Passw0rd-test"), Role.RECEIVER));
        donor = user("donor@example.com").roles("DONOR");
        receiver = user("receiver@example.com").roles("RECEIVER");
        List<Long> ids = categories.findAll().stream().map(c -> c.getId()).toList();
        categoryOne = ids.get(0);
        categoryTwo = ids.get(1);
    }

    @AfterEach
    void tearDown(){
        TestDb.clean(jdbc);
    }

    private long add(String title, String description, Long categoryId, long deadlineInHours) throws Exception{
        Map<String, Object> b = new HashMap<>();
        b.put("categoryId", categoryId);
        b.put("title", title);
        b.put("description", description);
        b.put("quantity", 5);
        b.put("unit", "boxes");
        b.put("pickupAddress", "Via Roma 1");
        b.put("availableUntil", Instant.now().plus(deadlineInHours, ChronoUnit.HOURS).toString());
        b.put("allergenInfo", "unknown");
        String response = mvc.perform(post("/api/donations").with(donor)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    @Test
    void browse_showsOnlyAvailableListingsBeforeTheirDeadline() throws Exception{
        long open = add("Open bread", "fresh", categoryOne, 24);
        long cancelled = add("Cancelled bread", "gone", categoryOne, 24);
        long reserved = add("Reserved bread", "taken", categoryOne, 24);
        long expired = add("Expired bread", "late", categoryOne, 24);
        mvc.perform(patch("/api/donations/" + cancelled + "/cancel").with(donor)).andExpect(status().isOk());
        jdbc.update("update food_donations set status = 'RESERVED' where id = ?", reserved);
        jdbc.update("update food_donations set available_until = now() - interval '1 hour' where id = ?", expired);

        mvc.perform(get("/api/donations").with(receiver))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(open))
                .andExpect(jsonPath("$.items[0].donorEmail").doesNotExist());
    }

    @Test
    void browse_filtersByCategory() throws Exception{
        add("Bread", "x", categoryOne, 24);
        add("Soup", "x", categoryTwo, 24);
        mvc.perform(get("/api/donations").param("categoryId", String.valueOf(categoryTwo)).with(receiver))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Soup"));
    }

    @Test
    void browse_searchesTitleAndDescription_ignoringCase() throws Exception{
        add("Sourdough loaves", "from the bakery", categoryOne, 24);
        add("Tomato soup", "SOURDOUGH croutons included", categoryOne, 24);
        add("Apples", "red", categoryOne, 24);
        mvc.perform(get("/api/donations").param("q", "sourDough").with(receiver))
                .andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void browse_treatsPercentAndUnderscoreAsOrdinaryCharacters() throws Exception{
        add("100% rye bread", "x", categoryOne, 24);
        add("Plain bread", "x", categoryOne, 24);
        add("Bread_roll", "x", categoryOne, 24);
        mvc.perform(get("/api/donations").param("q", "%").with(receiver))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("100% rye bread"));
        mvc.perform(get("/api/donations").param("q", "_").with(receiver))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Bread_roll"));
    }

    @Test
    void browse_listsSoonestDeadlineFirst() throws Exception{
        add("Third", "x", categoryOne, 72);
        add("First", "x", categoryOne, 2);
        add("Second", "x", categoryOne, 30);
        mvc.perform(get("/api/donations").with(receiver))
                .andExpect(jsonPath("$.items[0].title").value("First"))
                .andExpect(jsonPath("$.items[1].title").value("Second"))
                .andExpect(jsonPath("$.items[2].title").value("Third"));
    }

    @Test
    void browse_pagesTheResults() throws Exception{
        add("A", "x", categoryOne, 1);
        add("B", "x", categoryOne, 2);
        add("C", "x", categoryOne, 3);
        mvc.perform(get("/api/donations").param("size", "2").with(receiver))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/donations").param("size", "2").param("page", "1").with(receiver))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("C"));
    }

    @Test
    void browse_refusesInvalidPaging() throws Exception{
        mvc.perform(get("/api/donations").param("size", "0").with(receiver)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/donations").param("size", "51").with(receiver)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/donations").param("page", "-1").with(receiver)).andExpect(status().isBadRequest());
    }

    @Test
    void browse_requiresLogin() throws Exception{
        mvc.perform(get("/api/donations")).andExpect(status().isUnauthorized());
    }
}
