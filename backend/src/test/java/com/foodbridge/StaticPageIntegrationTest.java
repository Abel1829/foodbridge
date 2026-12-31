package com.foodbridge;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Version 9: the web page is served by the application without a login, and the data still needs one.
 * The tests use a small stand-in page in src/test/resources/static. The real page is built into the image.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaticPageIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    void rootAddress_isOpenToEveryone() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    void indexFile_isServedWithoutLogin() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"root\"")));
    }

    @Test
    void assetFiles_areServedWithoutLogin() throws Exception {
        mvc.perform(get("/assets/test.js")).andExpect(status().isOk());
    }

    @Test
    void data_stillRequiresLogin() throws Exception {
        mvc.perform(get("/api/donations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
    }
}
