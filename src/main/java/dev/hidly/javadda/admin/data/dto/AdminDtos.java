package dev.hidly.javadda.admin.data.dto;

import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

/** 운영에 필요한 필드만 반환해요. 사용자 엔티티와 Redis 세션을 직접 직렬화하지 않아요. */
public final class AdminDtos {
    private AdminDtos() {}
    public record Member(Long id, String email, String name, UserRole role, LocalDateTime registeredAt) {
        public static Member from(User u) { return new Member(u.getId(), u.getEmail(), u.getName(), u.getRole(), u.getRegisteredAt()); }
    }
    public record Device(String id, String name, String ipAddress, LocalDateTime createdAt, LocalDateTime lastUsedAt) {}
    public record Login(Long id, String deviceName, String ipAddress, LocalDateTime loggedInAt) {}
    public record MemberDetail(Member user, List<Device> sessions, List<Login> logins) {}
    public record RoleUpdate(@NotNull UserRole role) {}
    public record EnabledUpdate(@NotNull Boolean enabled) {}
    public record Posting(String id, String company, String title, JobFamily family, CareerLevel career,
                          String location, LocalDateTime deadline, List<String> required, List<String> preferred,
                          String summary, String url, LocalDateTime closedAt) {
        public static Posting from(JobPosting p) { return new Posting(p.getId(), p.getCompany().getName(), p.getTitle(), p.getFamily(), p.getCareer(), p.getLocation(), p.getDeadline(), p.getRequired(), p.getPreferred(), p.getSummary(), p.getUrl(), p.getClosedAt()); }
    }
    public record PostingUpdate(@NotBlank @Size(max=255) String title, @NotNull JobFamily family,
                                @NotNull CareerLevel career, @NotBlank @Size(max=100) String location,
                                LocalDateTime deadline, @NotNull @Size(max=100) List<@NotBlank @Size(max=100) String> required,
                                @NotNull @Size(max=100) List<@NotBlank @Size(max=100) String> preferred,
                                @NotBlank @Size(max=1000) String summary, @NotBlank @Size(max=1000) String url,
                                @NotNull Boolean closed) {}
    public record Business(String id, String name, String initial, String industry, String site,
                           String techBlog, CompanyCategory category, Integer displayOrder) {
        public static Business from(Company c) { return new Business(c.getId(), c.getName(), c.getInitial(), c.getIndustry(), c.getSite(), c.getTechBlog(), c.getCategory(), c.getDisplayOrder()); }
    }
    public record CompanyUpdate(@NotBlank @Size(max=255) String name, @NotBlank @Size(max=10) String initial,
                                @NotBlank @Size(max=255) String industry, @NotBlank @Size(max=500) String site,
                                @Size(max=500) String techBlog, CompanyCategory category, @NotNull @Min(0) Integer displayOrder) {}
    public record Overview(long users, long admins, long postings, long openPostings, long companies,
                           long resumes, long reports, long contests, long blogs, long aiCalls, long aiFailures) {}
}
