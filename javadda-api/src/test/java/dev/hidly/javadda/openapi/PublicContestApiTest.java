package dev.hidly.javadda.openapi;

import dev.hidly.javadda.apikey.data.repository.ApiKeyRepository;
import dev.hidly.javadda.apikey.data.repository.ApiRequestLogRepository;
import dev.hidly.javadda.contest.data.model.ContestLinkDto;
import dev.hidly.javadda.contest.data.entity.Contest;
import dev.hidly.javadda.contest.data.repository.ContestRepository;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 공개 API의 공모전 조회(전체, 접수 중, 접수 예정, 마감 임박, 날짜별 새 공모전, 분야별 수, 하나)예요. 검색어로 이 테스트의 공모전만 골라 봐요. */
@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
class PublicContestApiTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ApiKeyRepository keys;
    @Autowired ApiRequestLogRepository logs;
    @Autowired ContestRepository contests;
    @Autowired ObjectMapper json;

    private final String tag = "zz" + UUID.randomUUID().toString().substring(0, 8);
    private final List<String> ids = new ArrayList<>();
    private User member;
    private String key;

    @BeforeEach void setUp() throws Exception {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        save("open-today", null, today, "it", now);
        save("open-week", today.minusDays(3), today.plusDays(5), "idea", now.minusDays(2));
        save("open-far", null, today.plusDays(40), "it", now.minusDays(2));
        save("upcoming", today.plusDays(3), today.plusDays(20), "design", now);
        save("closed", null, today.minusDays(2), "it", now.minusDays(1));

        member = users.saveAndFlush(User.builder().email("contest-api-" + UUID.randomUUID() + "@example.com").name("공모전 테스트")
                .password("unused").role(UserRole.USER).build());
        String body = mvc.perform(post("/api/v1/api-keys").with(user(member.getEmail()).roles("USER")).contentType("application/json")
                        .content("{\"name\":\"공모전 봇\",\"purpose\":\"마감이 가까운 공모전을 알려 주는 봇을 만들어요\",\"scopes\":[\"contests:read\"]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode data = json.readTree(body).path("data");
        long id = data.path("id").asLong();
        mvc.perform(put("/api/v1/admin/manage/api-keys/" + id).with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{\"status\":\"approved\"}")).andExpect(status().isOk());
        String issued = mvc.perform(post("/api/v1/api-keys/" + id + "/issue").with(user(member.getEmail()).roles("USER")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        key = json.readTree(issued).path("data").path("key").asString();
    }

    @AfterEach void clean() {
        contests.deleteAllById(ids);
        keys.findAllByUserOrderByCreatedAtDesc(member).forEach(k -> {
            logs.findAllByApiKeyIdOrderByCreatedAtDescIdDesc(k.getId(), Pageable.unpaged()).forEach(logs::delete);
            keys.delete(k);
        });
        users.delete(member);
    }

    private void save(String name, LocalDate start, LocalDate deadline, String category, LocalDateTime seen) {
        String id = "c-test-" + tag + "-" + name;
        ids.add(id);
        contests.saveAndFlush(Contest.builder().id(id).title(tag + " " + name).organizer("테스트 주최").categories(List.of(category))
                .startDate(start).deadline(deadline).links(List.of(new ContestLinkDto("wevity", "https://example.com/" + name)))
                .firstSeenAt(seen).lastSeenAt(seen).build());
    }

    private org.springframework.test.web.servlet.ResultActions call(String path, String... params) throws Exception {
        var request = get("/api/public/v1" + path).header("X-API-Key", key).param("query", tag);
        for (int i = 0; i + 1 < params.length; i += 2) request = request.param(params[i], params[i + 1]);
        return mvc.perform(request);
    }

    @Test void listsByStatusAndDeadline() throws Exception {
        call("/contests").andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.items[0].title").value(tag + " open-today"))
                .andExpect(jsonPath("$.data.items[0].daysLeft").value(0))
                .andExpect(jsonPath("$.data.items[0].status").value("open"));
        call("/contests", "category", "it").andExpect(jsonPath("$.data.total").value(2));
        call("/contests", "status", "upcoming").andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].status").value("upcoming"));
        call("/contests/open").andExpect(jsonPath("$.data.total").value(3));
        call("/contests/upcoming").andExpect(jsonPath("$.data.items[0].title").value(tag + " upcoming"));
        call("/contests/closing").andExpect(jsonPath("$.data.total").value(2));
        call("/contests/closing", "days", "0").andExpect(jsonPath("$.data.total").value(1));
        call("/contests/closing", "days", "30").andExpect(jsonPath("$.data.total").value(3));
        call("/contests/closing", "days", "91").andExpect(status().isBadRequest());
        call("/contests", "status", "wrong").andExpect(status().isBadRequest());
        call("/contests", "category", "wrong").andExpect(status().isBadRequest());
    }

    @Test void findsNewContestsByDate() throws Exception {
        LocalDate today = LocalDate.now();
        String ofTag = "$.data.items[?(@.title =~ /" + tag + ".*/)]";
        mvc.perform(get("/api/public/v1/contests/new").header("X-API-Key", key).param("size", "100"))
                .andExpect(status().isOk()).andExpect(jsonPath(ofTag + ".title").value(org.hamcrest.Matchers.hasSize(2)));
        mvc.perform(get("/api/public/v1/contests/new").header("X-API-Key", key).param("date", today.minusDays(1).toString()).param("size", "100"))
                .andExpect(jsonPath(ofTag + ".status").value(org.hamcrest.Matchers.contains("closed")));
        mvc.perform(get("/api/public/v1/contests/new").header("X-API-Key", key).param("from", today.minusDays(2).toString()).param("size", "100"))
                .andExpect(jsonPath(ofTag + ".title").value(org.hamcrest.Matchers.hasSize(5)));
        mvc.perform(get("/api/public/v1/contests/new").header("X-API-Key", key).param("date", "2026-13-01")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/v1/contests/new").header("X-API-Key", key).param("from", today.minusDays(40).toString()))
                .andExpect(status().isBadRequest());
    }

    @Test void countsCategoriesAndFindsOne() throws Exception {
        mvc.perform(get("/api/public/v1/contests/categories").header("X-API-Key", key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(12)).andExpect(jsonPath("$.data[0].category").value("it"));
        mvc.perform(get("/api/public/v1/contests/" + ids.getLast()).header("X-API-Key", key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("closed")).andExpect(jsonPath("$.data.daysLeft").value(-2));
        mvc.perform(get("/api/public/v1/contests/c-none").header("X-API-Key", key)).andExpect(status().isNotFound());
    }
}
