package dev.hidly.javadda.apikey;

import dev.hidly.javadda.apikey.data.repository.ApiKeyRepository;
import dev.hidly.javadda.apikey.data.repository.ApiRequestLogRepository;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import dev.hidly.javadda.user.data.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** API 키를 요청하고, 관리자가 승인하고, 발급받아 권한과 한도대로 공개 API를 부르는 흐름이에요. 호출 기록이 커밋되어서 끝나면 지워요. */
@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
@AutoConfigureMockMvc
class ApiKeyFlowTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ApiKeyRepository keys;
    @Autowired ApiRequestLogRepository logs;
    @Autowired ObjectMapper json;
    private final List<User> created = new ArrayList<>();

    @AfterEach void clean() {
        for (User u : created) {
            keys.findAllByUserOrderByCreatedAtDesc(u).forEach(k -> {
                logs.findAllByApiKeyIdOrderByCreatedAtDescIdDesc(k.getId(), org.springframework.data.domain.Pageable.unpaged()).forEach(logs::delete);
                keys.delete(k);
            });
            users.delete(u);
        }
    }

    private User member() {
        User u = users.saveAndFlush(User.builder().email("api-test-" + UUID.randomUUID() + "@example.com").name("API 테스트")
                .password("unused").role(UserRole.USER).build());
        created.add(u);
        return u;
    }

    private JsonNode request(User u, String scopes) throws Exception {
        String body = mvc.perform(post("/api/v1/api-keys").with(user(u.getEmail()).roles("USER")).contentType("application/json")
                        .content("{\"name\":\"내 서비스\",\"purpose\":\"취업 준비생에게 공고를 알려 주는 봇을 만들어요\",\"scopes\":" + scopes + "}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data");
    }

    private String issue(User u, long id) throws Exception {
        String body = mvc.perform(post("/api/v1/api-keys/" + id + "/issue").with(user(u.getEmail()).roles("USER")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("key").asString();
    }

    @Test void requestApproveCallAndRevoke() throws Exception {
        User u = member();
        JsonNode created = request(u, "[\"postings:read\",\"stats:read\"]");
        long id = created.path("id").asLong();
        org.junit.jupiter.api.Assertions.assertTrue(created.path("prefix").isNull());

        mvc.perform(get("/api/public/v1/postings")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error.code").value("C4014"));
        mvc.perform(get("/api/public/v1/postings").header("X-API-Key", "jvd_wrong")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/api-keys/" + id + "/issue").with(user(u.getEmail()).roles("USER")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("C4099"));

        mvc.perform(put("/api/v1/admin/manage/api-keys/" + id).with(user("operator").roles("ADMIN")).contentType("application/json")
                        .content("{\"status\":\"approved\",\"scopes\":[\"postings:read\"],\"perMinute\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("approved"))
                .andExpect(jsonPath("$.data.requestedScopes.length()").value(2)).andExpect(jsonPath("$.data.scopes.length()").value(1));
        String old = issue(u, id);
        String key = issue(u, id);
        mvc.perform(get("/api/public/v1/postings").header("X-API-Key", old)).andExpect(status().isUnauthorized());
        User stranger = member();
        mvc.perform(post("/api/v1/api-keys/" + id + "/issue").with(user(stranger.getEmail()).roles("USER"))).andExpect(status().isNotFound());

        mvc.perform(get("/api/public/v1/postings").param("size", "5").header("X-API-Key", key))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray()).andExpect(header().exists("X-RateLimit-Remaining"));
        mvc.perform(get("/api/public/v1/stats/postings").header("X-API-Key", key)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("C4033"));
        mvc.perform(get("/api/public/v1/postings").header("X-API-Key", key)).andExpect(status().isOk());
        mvc.perform(get("/api/public/v1/postings").header("X-API-Key", key)).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        mvc.perform(get("/api/v1/api-keys/" + id + "/usage").with(user(u.getEmail()).roles("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total.calls").value(4))
                .andExpect(jsonPath("$.data.total.limited").value(1)).andExpect(jsonPath("$.data.recent.length()").value(4));
        mvc.perform(get("/api/v1/admin/manage/api-usage").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.usage.keys").isArray());

        User other = member();
        mvc.perform(get("/api/v1/api-keys/" + id + "/usage").with(user(other.getEmail()).roles("USER"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/api-keys/" + id).with(user(other.getEmail()).roles("USER"))).andExpect(status().isNotFound());

        mvc.perform(delete("/api/v1/api-keys/" + id).with(user(u.getEmail()).roles("USER"))).andExpect(status().isOk());
        mvc.perform(get("/api/public/v1/postings").header("X-API-Key", key)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/admin/manage/api-keys/" + id).with(user("operator").roles("ADMIN")).contentType("application/json")
                .content("{\"status\":\"approved\"}")).andExpect(status().isConflict());
    }

    @Test void validatesRequestsAndLimitsKeyCount() throws Exception {
        User u = member();
        mvc.perform(post("/api/v1/api-keys").with(user(u.getEmail()).roles("USER")).contentType("application/json")
                .content("{\"name\":\"a\",\"purpose\":\"짧음\",\"scopes\":[\"postings:read\"]}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/api-keys").with(user(u.getEmail()).roles("USER")).contentType("application/json")
                .content("{\"name\":\"a\",\"purpose\":\"충분히 긴 사유를 적었어요\",\"scopes\":[\"unknown:read\"]}")).andExpect(status().isBadRequest());
        for (int i = 0; i < 5; i++) request(u, "[\"contests:read\"]");
        mvc.perform(post("/api/v1/api-keys").with(user(u.getEmail()).roles("USER")).contentType("application/json")
                        .content("{\"name\":\"a\",\"purpose\":\"충분히 긴 사유를 적었어요\",\"scopes\":[\"postings:read\"]}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("C4094"));
        mvc.perform(get("/api/v1/api-keys").with(user(u.getEmail()).roles("USER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5)).andExpect(jsonPath("$.data[0].owner").doesNotExist());
        mvc.perform(get("/api/v1/api-keys")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/api-keys/scopes")).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(6));
        mvc.perform(get("/api/v1/admin/manage/api-keys").with(user(u.getEmail()).roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/manage/api-keys").param("status", "pending").with(user("operator").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].owner.email").exists());
    }

    @Test void publicEndpointsAnswerForEachScope() throws Exception {
        User u = member();
        JsonNode created = request(u, "[\"postings:read\",\"companies:read\",\"skills:read\",\"stats:read\",\"blogs:read\",\"contests:read\"]");
        long id = created.path("id").asLong();
        mvc.perform(put("/api/v1/admin/manage/api-keys/" + id).with(user("operator").roles("ADMIN"))
                .contentType("application/json").content("{\"status\":\"approved\"}")).andExpect(status().isOk());
        String key = issue(u, id);
        for (String path : List.of("/postings", "/companies", "/skills", "/skills/스프링", "/stats/postings", "/blogs", "/blogs/outlook", "/contests")) {
            mvc.perform(get("/api/public/v1" + path).header("X-API-Key", key)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/public/v1/postings").param("size", "101").header("X-API-Key", key)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/v1/postings/없는공고").header("X-API-Key", key)).andExpect(status().isNotFound());
    }
}
