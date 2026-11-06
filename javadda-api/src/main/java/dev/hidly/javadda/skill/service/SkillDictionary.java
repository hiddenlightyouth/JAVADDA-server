package dev.hidly.javadda.skill.service;

import dev.hidly.javadda.skill.data.model.CourseResponseDto;
import dev.hidly.javadda.skill.data.entity.Course;
import dev.hidly.javadda.skill.data.entity.Skill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 스킬 표기, 레이더 축, 시장 비율, 강의를 한 번에 읽어 둔 표예요. 진단 계산이 스킬마다 DB를 묻지 않게 해요.
 * 만든 뒤에는 바뀌지 않아서 여러 요청이 같이 써도 돼요.
 */
public class SkillDictionary {
    public static final List<String> AXES = List.of("언어", "프레임워크", "데이터베이스", "인프라", "협업", "CS 기초");
    private static final String DEFAULT_AXIS = "CS 기초";
    private static final double DEFAULT_SHARE = 0.1;

    private final Map<String, Skill> skills;
    /** 소문자 표기에서 하나로 모은 이름으로 */
    private final Map<String, String> canonicalNames;
    private final Map<String, List<CourseResponseDto>> courses;
    private final List<String> sortedNames;
    /** 스킬마다 서류에서 찾는 정규식. 찾을 표기가 없으면 빠져요. */
    private final Map<String, Pattern> patterns;

    public SkillDictionary(List<Skill> skillList, List<Course> courseList) {
        this.skills = skillList.stream().collect(Collectors.toUnmodifiableMap(Skill::getName, skill -> skill));
        Map<String, String> names = new HashMap<>();
        for (Skill skill : skillList) {
            names.put(skill.getName().toLowerCase(), skill.getName());
        }
        for (Skill skill : skillList) {
            for (String alias : skill.getAliases()) {
                names.put(alias.toLowerCase(), skill.getName());
            }
        }
        this.canonicalNames = Map.copyOf(names);
        this.courses = courseList.stream()
                .sorted(Comparator.comparing(Course::getId))
                .collect(Collectors.groupingBy(Course::getSkill,
                        Collectors.mapping(CourseResponseDto::from, Collectors.toUnmodifiableList())));
        this.sortedNames = skillList.stream()
                .map(Skill::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        Map<String, Pattern> compiled = new HashMap<>();
        for (String skill : sortedNames) {
            Pattern pattern = compile(termsOf(skill));
            if (pattern != null) {
                compiled.put(skill, pattern);
            }
        }
        this.patterns = Map.copyOf(compiled);
    }

    /** 이 스킬을 글에서 찾는 정규식이에요. 찾을 표기가 없으면 null이에요. */
    public Pattern patternOf(String skill) {
        return patterns.get(skill);
    }

    /** 글에 나온 스킬을 많이 나온 순서로 돌려줘요. 공고 원문에서 역량을 어림할 때 써요. */
    public List<String> findIn(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Map<String, Integer> counts = new HashMap<>();
        patterns.forEach((skill, pattern) -> {
            Matcher matcher = pattern.matcher(text);
            int count = 0;
            while (matcher.find()) {
                count++;
            }
            if (count > 0) {
                counts.put(skill, count);
            }
        });
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .toList();
    }


    /** 스킬 이름을 하나의 표기로 바꿔요. 모르는 이름은 앞뒤 공백만 떼고 그대로 둬요. */
    public String canonical(String name) {
        String trimmed = name == null ? "" : name.strip();
        return canonicalNames.getOrDefault(trimmed.toLowerCase(), trimmed);
    }

    public String axisOf(String skill) {
        Skill found = skills.get(skill);
        return found == null ? DEFAULT_AXIS : found.getAxis();
    }

    public double shareOf(String skill) {
        Skill found = skills.get(skill);
        return found == null || found.getMarketShare() == null ? DEFAULT_SHARE : found.getMarketShare();
    }

    /** 모은 공고 비중이에요. 모르면 null이에요(계산에 쓰는 shareOf는 0.1로 어림해요). */
    public Double knownShareOf(String skill) {
        Skill found = skills.get(skill);
        return found == null ? null : found.getMarketShare();
    }

    /** 모은 6개월 변화예요. 모르면 null이에요. */
    public Integer knownChangeOf(String skill) {
        Skill found = skills.get(skill);
        return found == null ? null : found.getMarketChange();
    }

    public int changeOf(String skill) {
        Skill found = skills.get(skill);
        return found == null || found.getMarketChange() == null ? 0 : found.getMarketChange();
    }

    public List<CourseResponseDto> coursesFor(String skill) {
        return courses.getOrDefault(skill, List.of());
    }

    public List<String> names() {
        return sortedNames;
    }

    /** 서류에서 찾을 표기들이에요. 이름과 별칭을 모두 담아요. */
    public Set<String> termsOf(String skill) {
        Set<String> terms = new LinkedHashSet<>();
        terms.add(skill);
        Skill found = skills.get(skill);
        if (found != null) {
            terms.addAll(found.getAliases());
        }
        return terms;
    }

    /** 영어 낱말과 헷갈려서 서류에서는 찾지 않는 별칭이에요. 다른 표기(Next.js, Node.js, 테스트 코드)로 찾아요. */
    private static final Set<String> DROPPED_TERMS = Set.of("test", "next", "node");
    /**
     * 대소문자를 맞춰야만 스킬로 보는 별칭과 그 정규식이에요. go, os 같은 영어 낱말을 걸러요.
     * Go 뒤에 영어 소문자 낱말이 이어지면(Go to market) 영어 문장으로 봐요.
     * Spring은 뒤에 Batch, Security 같은 다른 스킬 이름이 오면 Spring Boot로 세지 않아요.
     */
    private static final Map<String, String> CASE_SENSITIVE_TERMS = Map.of(
            "go", "Go(?! [a-z])", "os", "OS", "ts", "TS", "js", "JS", "sql", "SQL",
            "spring", "Spring(?! ?(?:Batch|Security|AI|Cloud|Data|Boot))");

    /** 스킬 하나의 표기를 모두 담은 정규식이에요. 긴 표기부터 맞춰서 Spring Boot를 Spring으로 두 번 세지 않아요. */
    private static Pattern compile(Set<String> terms) {
        List<String> insensitive = new ArrayList<>();
        List<String> sensitive = new ArrayList<>();
        for (String term : terms) {
            String key = term.toLowerCase();
            if (DROPPED_TERMS.contains(key)) {
                continue;
            }
            if (CASE_SENSITIVE_TERMS.containsKey(key)) {
                sensitive.add(CASE_SENSITIVE_TERMS.get(key));
            } else {
                insensitive.add(term);
            }
        }
        if (insensitive.isEmpty() && sensitive.isEmpty()) {
            return null;
        }
        Comparator<String> longestFirst = Comparator.comparingInt(String::length).reversed();
        insensitive.sort(longestFirst);
        sensitive.sort(longestFirst);
        List<String> alternatives = new ArrayList<>();
        if (!insensitive.isEmpty()) {
            alternatives.add("(?iu:" + String.join("|", insensitive.stream().map(Pattern::quote).toList()) + ")");
        }
        alternatives.addAll(sensitive);
        // 앞뒤가 영문이나 숫자면 다른 낱말의 일부예요(JavaScript 안의 Java). "자바스크립트"도 자바로 세지 않아요.
        return Pattern.compile("(?<![A-Za-z0-9+#.])(?:" + String.join("|", alternatives) + ")(?![A-Za-z0-9+#]|스크립트)");
    }

    /**
     * 친 글자에 맞는 스킬 이름을 골라요. 이름이나 별칭이 친 글자로 시작하면 앞에, 가운데에 들어 있으면 뒤에 둬요.
     */
    public List<String> suggest(String query, Set<String> exclude, int limit) {
        String q = query == null ? "" : query.strip().toLowerCase();
        if (q.isEmpty()) {
            return List.of();
        }
        Set<String> aliased = canonicalNames.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(q))
                .map(Map.Entry::getValue)
                .collect(Collectors.toSet());
        return sortedNames.stream()
                .filter(name -> !exclude.contains(name))
                .filter(name -> rank(name, q, aliased) >= 0)
                .sorted(Comparator.comparingInt(name -> rank(name, q, aliased)))
                .limit(limit)
                .toList();
    }

    private static int rank(String name, String q, Set<String> aliased) {
        String lower = name.toLowerCase();
        if (lower.startsWith(q) || aliased.contains(name)) {
            return 0;
        }
        return lower.contains(q) ? 1 : -1;
    }
}
