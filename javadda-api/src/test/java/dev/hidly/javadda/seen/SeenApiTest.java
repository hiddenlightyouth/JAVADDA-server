package dev.hidly.javadda.seen;

import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 읽음 표시와 화면을 연 때를 계정에 적고 읽어요. */
@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
@Transactional
class SeenApiTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    private User member() {
        return users.saveAndFlush(User.builder().email("seen-" + UUID.randomUUID() + "@example.com").name("읽음").password("x").build());
    }

    @Test void readsAreSavedOncePerKey() throws Exception {
        User member = member();
        mvc.perform(post("/api/v1/reads").with(user(member.getEmail()).roles("USER")).contentType("application/json")
                        .content("{\"keys\":[\"posting:toss-be-1\",\"page:https://example.com/a\",\"posting:toss-be-1\"]}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/reads").with(user(member.getEmail()).roles("USER")).contentType("application/json")
                        .content("{\"keys\":[\"posting:toss-be-1\"]}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/reads").with(user(member.getEmail()).roles("USER")))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data", containsInAnyOrder("posting:toss-be-1", "page:https://example.com/a")));
        mvc.perform(post("/api/v1/reads").with(user(member.getEmail()).roles("USER")).contentType("application/json").content("{\"keys\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test void visitsStartNowAndMove() throws Exception {
        User member = member();
        mvc.perform(get("/api/v1/visits").with(user(member.getEmail()).roles("USER")))
                .andExpect(jsonPath("$.data.explore", notNullValue()))
                .andExpect(jsonPath("$.data.blogs", notNullValue()))
                .andExpect(jsonPath("$.data.contests", notNullValue()));
        mvc.perform(put("/api/v1/visits/contests").with(user(member.getEmail()).roles("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.contests", notNullValue()));
        mvc.perform(put("/api/v1/visits/nope").with(user(member.getEmail()).roles("USER")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("C002"));
    }

    @Test void signedOutIsRejected() throws Exception {
        mvc.perform(get("/api/v1/reads")).andExpect(status().isUnauthorized());
    }
}
