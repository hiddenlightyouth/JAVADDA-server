package dev.hidly.javadda.contest.service.source;

import dev.hidly.javadda.crawl.service.CrawlHttp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** 링커리어예요. 화면이 쓰는 GraphQL로 모집 중(OPEN)인 공모전(activityTypeID 3)을 최신순으로 읽어요. */
@Component
@RequiredArgsConstructor
public class LinkareerSource implements ContestSource {
    private static final String API = "https://api.linkareer.com/graphql";
    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGES = 20;
    private static final String QUERY = "query($page:Int!,$size:Int!){activities(filterBy:{activityTypeID:\"3\",status:OPEN},"
            + "orderBy:{field:CREATED_AT,direction:DESC},pagination:{page:$page,pageSize:$size})"
            + "{totalCount nodes{id title organizationName recruitStartAt recruitCloseAt categories{name} thumbnailImage{url}}}}";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final CrawlHttp http;

    @Override
    public String site() {
        return "linkareer";
    }

    @Override
    public List<RawContest> list(Runnable pause) {
        List<RawContest> contests = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            if (page > 1) {
                pause.run();
            }
            String body = http.objectMapper().createObjectNode()
                    .put("query", QUERY)
                    .set("variables", http.objectMapper().createObjectNode().put("page", page).put("size", PAGE_SIZE))
                    .toString();
            JsonNode nodes = http.objectMapper()
                    .readTree(http.post(API, "application/json", body, "application/json"))
                    .path("data").path("activities").path("nodes");
            if (!nodes.isArray() || nodes.isEmpty()) {
                break;
            }
            for (JsonNode node : nodes) {
                List<String> names = new ArrayList<>();
                node.path("categories").forEach(category -> names.add(category.path("name").asString("")));
                contests.add(new RawContest(site(),
                        "https://linkareer.com/activity/" + node.path("id").asString(""),
                        node.path("title").asString(""),
                        node.path("organizationName").asString(null),
                        names,
                        dateOf(node.path("recruitStartAt")),
                        dateOf(node.path("recruitCloseAt")),
                        node.path("thumbnailImage").path("url").asString(null),
                        null));
            }
            if (nodes.size() < PAGE_SIZE) {
                break;
            }
        }
        return contests;
    }

    private static LocalDate dateOf(JsonNode millis) {
        return millis.isNumber() ? Instant.ofEpochMilli(millis.asLong()).atZone(SEOUL).toLocalDate() : null;
    }
}
