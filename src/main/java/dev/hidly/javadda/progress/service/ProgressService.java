package dev.hidly.javadda.progress.service;

import dev.hidly.javadda.common.redis.RedisService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.InvalidParameterException;
import dev.hidly.javadda.progress.data.dto.ProgressResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 진행률을 Redis에 두고 읽어요. 서버가 여러 대여도 어느 서버에 물어도 같은 값이에요.
 * 화면이 만든 진행률 아이디(X-Progress-Id)는 계정마다 따로 두어서 남의 진행률을 읽을 수 없어요. 리포트는 리포트 아이디로 둬요.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProgressService {
    /** AI를 쓰는 요청에 화면이 붙이는 진행률 아이디 헤더예요. 이 아이디로 GET /progress/{id}를 물어요. */
    public static final String PROGRESS_HEADER = "X-Progress-Id";
    private static final String PREFIX = "progress:";
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    private final RedisService redisService;
    private final ObjectMapper objectMapper;

    /** 화면이 보낸 아이디로 진행률을 만들어요. 아이디가 없으면 남기지 않는 진행률이에요. */
    public Progress forRequest(String email, String progressId) {
        if (progressId == null || progressId.isBlank()) {
            return Progress.none();
        }
        return create(userKey(email, progressId));
    }

    public Progress forReport(Long reportId) {
        return create(reportKey(reportId));
    }

    public Optional<ProgressResponseDto> findReport(Long reportId) {
        return read(reportKey(reportId));
    }

    public GlobalResponse<ProgressResponseDto> getProgress(String email, String progressId) {
        return GlobalResponse.ok(read(userKey(email, progressId)).orElseGet(() -> ProgressResponseDto.builder()
                .progress(0)
                .stage("waiting")
                .status("running")
                .updatedAt(LocalDateTime.now())
                .build()));
    }

    private Progress create(String key) {
        return new Progress(value -> redisService.setValues(key, objectMapper.writeValueAsString(value), TTL));
    }

    private Optional<ProgressResponseDto> read(String key) {
        Object value = redisService.getValues(key);
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value.toString(), ProgressResponseDto.class));
        } catch (RuntimeException e) {
            log.warn("[read] 진행률을 읽지 못함: {}", key);
            return Optional.empty();
        }
    }

    private static String userKey(String email, String progressId) {
        if (progressId == null || !ID.matcher(progressId).matches()) {
            throw new InvalidParameterException();
        }
        return PREFIX + "user:" + email + ":" + progressId;
    }

    private static String reportKey(Long reportId) {
        return PREFIX + "report:" + reportId;
    }
}
