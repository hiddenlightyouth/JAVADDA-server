package dev.hidly.javadda.admin.data.dto;

import dev.hidly.javadda.company.data.entity.Company;
import dev.hidly.javadda.company.data.enums.CompanyCategory;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.data.enums.UserRole;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 운영에 필요한 필드만 반환해요. 사용자 엔티티와 Redis 세션을 직접 직렬화하지 않아요. */
public final class AdminDtos {
    private AdminDtos() {}
    public record Member(Long id, String email, String name, UserRole role, boolean socialOnly, boolean passwordChangeRequired,
                         LocalDateTime suspendedAt, String suspendReason, LocalDateTime registeredAt) {
        public static Member from(User u) {
            return new Member(u.getId(), u.getEmail(), u.getName(), u.getRole(), u.isSocialOnly(), u.isPasswordChangeRequired(),
                    u.getSuspendedAt(), u.getSuspendReason(), u.getRegisteredAt());
        }
    }
    /** 이용 정지와 해제예요. 사유는 정지할 때만 남기고 200자까지예요. */
    public record SuspensionUpdate(boolean suspended, @jakarta.validation.constraints.Size(max = 200) String reason) {}
    /** 관리자가 초기화한 임시 비밀번호예요. 이 응답에서 한 번만 보여줘요. */
    public record PasswordReset(String password) {}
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
    /** AI 호출 한 번이에요. cost는 설정한 단가로 어림한 달러이고, 단가를 모르면 null이에요. */
    public record AiCallRow(Long id, String provider, String model, String purpose, int inputTokens, int outputTokens,
                            long latencyMs, boolean success, String error, LocalDateTime createdAt, Double cost) {}
    /**
     * AI 호출 하나의 자세한 내용이에요. system은 지금의 프롬프트 파일이라 그때와 다를 수 있어요.
     * input과 output은 보관 기간(retentionDays) 동안만 있고, 지났거나 남기기 전 호출이면 null이에요.
     */
    public record AiCallDetail(AiCallRow call, String system, String input, String output, int retentionDays) {}
    /** 합계예요. cost는 단가를 아는 호출만 더한 달러이고, unpricedCalls는 단가를 몰라 빠진 호출 수예요. latencyMs는 합이에요. */
    public record AiTotals(long calls, long failures, long inputTokens, long outputTokens, double cost,
                           long unpricedCalls, long latencyMs) {}
    public record AiDay(LocalDate date, long calls, long failures, long inputTokens, long outputTokens, double cost) {}
    /** 모델이나 용도 하나의 합계예요. 단가(토큰 100만 개당 달러)는 모델 묶음에만 있어요. */
    public record AiGroup(String key, String label, String provider, AiTotals total, Double inputPrice, Double outputPrice) {}
    /** days가 0이면 전체 기간이고, previous는 바로 앞 같은 길이의 기간이에요(전체 기간이면 null). */
    public record AiUsage(int days, LocalDate from, LocalDate to, double krwPerUsd, AiTotals total, AiTotals previous,
                          List<AiDay> daily, List<AiGroup> models, List<AiGroup> purposes) {}
}
