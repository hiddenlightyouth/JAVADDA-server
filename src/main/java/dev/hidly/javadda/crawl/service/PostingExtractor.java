package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.crawl.service.source.CrawlDates;
import dev.hidly.javadda.crawl.service.source.RawPosting;
import dev.hidly.javadda.posting.data.enums.CareerLevel;
import dev.hidly.javadda.posting.data.enums.JobFamily;
import dev.hidly.javadda.skill.service.SkillDictionary;
import dev.hidly.javadda.skill.service.SkillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 공고 원문을 서비스의 공고 모양(직군, 경력, 지역, 필수와 우대 역량, 소개, 마감)으로 정리해요.
 * AI가 읽고, 쓸 수 없으면 제목과 스킬 사전으로 어림해요. 신입과 주니어가 지원할 수 없는 공고(경력 3년 넘게)는 버려요.
 */
@Component
@RequiredArgsConstructor
public class PostingExtractor {
    private static final int MAX_TEXT = 12_000;
    private static final int MAX_SKILLS = 8;

    /** 개발 공고로 보이는 제목이에요. 이 제목만 AI로 읽어서 비용을 줄여요. */
    public static final Pattern DEV_TITLE = Pattern.compile(
            "(?i)(engineer|developer|개발자|개발 엔지니어|소프트웨어|software|server|서버|backend|back-end|백엔드|frontend|front-end|프론트엔드|"
                    + "\\bios\\b|android|안드로이드|devops|\\bsre\\b|\\bml\\b|machine learning|머신러닝|인프라|infra|\\bqa\\b|programmer|프로그래머)");
    private static final Pattern NON_DEV_TITLE = Pattern.compile(
            "(?i)(사업개발|사업 개발|부동산|설비|운영 담당|counsel|legal|변호사|designer|디자이너|marketing|마케팅|sales|영업|recruit|채용 담당|\\bhr\\b|인사|재무|회계|법무|변리사|상담|비서|"
                    + "manager|매니저|lead|리드|head of|director|principal|staff)");
    private static final Pattern YEARS = Pattern.compile("(\\d{1,2})\\s*년\\s*이상");
    /** 한국 근무지로 보는 지역 이름이에요. AI 없이 읽을 때 해외 공고를 걸러요. */
    private static final Pattern KOREA = Pattern.compile("(?i)(korea|seoul|bundang|pangyo|gwacheon|busan|한국|서울|경기|판교|분당|과천|부산|대전|제주)");

    private final AiService aiService;
    private final SkillService skillService;

    public record Extracted(JobFamily family, CareerLevel career, String location, List<String> required, List<String> preferred,
                            String summary, LocalDateTime deadline) {
    }

    record Input(String company, String title, String location, String text) {
    }

    record AiPosting(boolean relevant, String family, String career, String location, List<String> required,
                     List<String> preferred, String summary, String deadline) {
    }

    public static boolean looksLikeDevPosting(String title) {
        return title != null && DEV_TITLE.matcher(title).find() && !NON_DEV_TITLE.matcher(title).find();
    }

    /** 서비스에 올릴 공고면 정리한 값을, 아니면 빈 값을 돌려줘요. */
    public Optional<Extracted> extract(String companyName, RawPosting raw, String detail, Optional<AiService.AiModel> model) {
        String text = PageText.limit(detail == null ? "" : detail, MAX_TEXT);
        SkillDictionary dictionary = skillService.getDictionary();
        Optional<AiPosting> reply = aiService.generate(model, "posting",
                new Input(companyName, raw.title(), raw.location(), text), AiPosting.class, 2000);
        if (reply.isPresent()) {
            AiPosting ai = reply.get();
            CareerLevel career = careerOf(ai.career());
            if (!ai.relevant() || career == null) {
                return Optional.empty();
            }
            List<String> required = canonical(ai.required(), dictionary);
            List<String> preferred = canonical(ai.preferred(), dictionary).stream().filter(skill -> !required.contains(skill)).toList();
            if (required.isEmpty()) {
                return Optional.empty();
            }
            LocalDateTime deadline = ai.deadline() == null || ai.deadline().isBlank() ? raw.deadline() : CrawlDates.parse(ai.deadline());
            return Optional.of(new Extracted(familyOf(ai.family(), raw.title()), career,
                    blankOr(ai.location(), raw.location()), required, preferred, blankOr(ai.summary(), raw.title()), deadline));
        }
        return extractByRules(raw, text, dictionary);
    }

    private Optional<Extracted> extractByRules(RawPosting raw, String text, SkillDictionary dictionary) {
        if (!looksLikeDevPosting(raw.title())) {
            return Optional.empty();
        }
        if (raw.location() != null && !raw.location().isBlank() && !KOREA.matcher(raw.location()).find()) {
            return Optional.empty();
        }
        CareerLevel career = careerByRules(raw.title(), text);
        if (career == null) {
            return Optional.empty();
        }
        List<String> skills = dictionary.findIn(text);
        if (skills.isEmpty()) {
            return Optional.empty();
        }
        List<String> required = skills.stream().limit(6).toList();
        List<String> preferred = skills.stream().skip(6).limit(4).toList();
        String summary = text.lines().map(String::strip).filter(line -> line.length() >= 20).findFirst().orElse(raw.title());
        return Optional.of(new Extracted(familyOf(null, raw.title()), career, blankOr(raw.location(), "서울"), required, preferred,
                summary.length() <= 200 ? summary : summary.substring(0, 197) + "...", raw.deadline()));
    }

    /** 경력 3년 이상을 요구하거나, 제목에 경력이라고만 적혀 있으면 null이에요(서비스 대상이 아니에요). */
    static CareerLevel careerByRules(String title, String text) {
        String all = title + "\n" + text;
        if (all.contains("신입")) {
            return CareerLevel.ENTRY;
        }
        if (all.contains("경력 무관") || all.contains("경력무관")) {
            return CareerLevel.ANY;
        }
        Matcher matcher = YEARS.matcher(all);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1)) <= 2 ? CareerLevel.JUNIOR : null;
        }
        return title.contains("경력") ? null : CareerLevel.JUNIOR;
    }

    private static CareerLevel careerOf(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.strip().toLowerCase()) {
            case "entry" -> CareerLevel.ENTRY;
            case "junior" -> CareerLevel.JUNIOR;
            case "any" -> CareerLevel.ANY;
            default -> null;
        };
    }

    private static JobFamily familyOf(String value, String title) {
        if (value != null) {
            for (JobFamily family : JobFamily.values()) {
                if (family.getValue().equalsIgnoreCase(value.strip())) {
                    return family;
                }
            }
        }
        String lower = title == null ? "" : title.toLowerCase();
        if (lower.matches(".*(frontend|front-end|프론트|web\\s|웹 ).*")) {
            return JobFamily.FRONTEND;
        }
        if (lower.matches(".*(\\bios\\b|android|mobile|모바일|flutter|안드로이드).*")) {
            return JobFamily.MOBILE;
        }
        if (lower.matches(".*(data|데이터|\\bml\\b|machine learning|머신러닝).*")) {
            return JobFamily.DATA;
        }
        if (lower.matches(".*(devops|\\bsre\\b|infra|인프라|cloud|클라우드|platform engineer).*")) {
            return JobFamily.DEVOPS;
        }
        return JobFamily.BACKEND;
    }

    private static List<String> canonical(List<String> skills, SkillDictionary dictionary) {
        Set<String> names = new LinkedHashSet<>();
        if (skills != null) {
            for (String skill : skills) {
                if (skill != null && !skill.isBlank()) {
                    String name = dictionary.canonical(skill);
                    names.add(name.length() <= 100 ? name : name.substring(0, 100));
                }
            }
        }
        return names.stream().limit(MAX_SKILLS).toList();
    }

    private static String blankOr(String value, String fallback) {
        return value == null || value.isBlank() ? (fallback == null ? "" : fallback) : value.strip();
    }
}
