package dev.hidly.javadda.openapi.dto;

import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.posting.data.enums.PostingSource;
import dev.hidly.javadda.skill.data.dto.CourseResponseDto;

import java.time.LocalDateTime;
import java.util.List;

/** 공개 API의 응답이에요. 화면용 응답과 따로 두어서 화면이 바뀌어도 이 모양은 그대로예요. */
public final class PublicDtos {
    private PublicDtos() {}

    public record Page<T>(List<T> items, int page, int size, long total, boolean hasNext) {
        public static <T> Page<T> of(List<T> all, int page, int size) {
            int from = Math.min(all.size(), page * size);
            int to = Math.min(all.size(), from + size);
            return new Page<>(all.subList(from, to), page, size, all.size(), to < all.size());
        }
    }

    public record CompanyRef(String id, String name) {}

    public record Posting(String id, CompanyRef company, String title, JobFamily family, CareerLevel career, String location,
                          LocalDateTime postedAt, LocalDateTime deadline, List<String> required, List<String> preferred,
                          String summary, String url, PostingSource source, LocalDateTime closedAt) {}

    public record Company(String id, String name, String logo, String industry, CompanyCategory category, String site,
                          String techBlog, int openPostings) {}

    /**
     * share는 같은 직군 공고 중 이 스킬을 적은 비율(0에서 1), change는 최근 6개월 비율 변화(%p)예요. 모르면 null이에요.
     * courses는 스킬 하나를 부를 때만 있고 목록에서는 null이에요.
     */
    public record Skill(String name, String axis, List<String> aliases, Double share, Integer change, List<CourseResponseDto> courses) {}

    public record Count(String key, long count) {}

    public record SkillCount(String skill, long count, double share) {}

    public record CompanyCount(String id, String name, long count) {}

    public record Stats(long openPostings, long postedThisWeek, long closingThisWeek, long rolling, List<Count> byFamily,
                        List<Count> byCareer, List<Count> byCategory, List<CompanyCount> topCompanies,
                        List<SkillCount> requiredSkills, List<SkillCount> preferredSkills, LocalDateTime generatedAt) {}
}
