package dev.hidly.javadda.ai;

import dev.hidly.javadda.ai.data.enums.AiProvider;
import dev.hidly.javadda.ai.data.repository.AiCallContentRepository;
import dev.hidly.javadda.ai.data.repository.AiCallRepository;
import dev.hidly.javadda.ai.service.AiCallContentCleaner;
import dev.hidly.javadda.ai.service.AiCallRecorder;
import dev.hidly.javadda.ai.service.AiService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"crawl.enabled=false", "crawl.on-startup=false"})
class AiCallRecorderTest {
    @Autowired AiCallRecorder recorder;
    @Autowired AiCallRepository calls;
    @Autowired AiCallContentRepository contents;
    @Autowired AiCallContentCleaner cleaner;

    @Test void recordsInputAndOutputBesideTheCall() {
        String purpose = "test-" + UUID.randomUUID().toString().substring(0, 8);
        recorder.record(new AiService.AiModel("claude-sonnet-5-5", AiProvider.CLAUDE, "Claude Sonnet 5.5"), purpose, 10, 5, 100, null,
                "{\"q\":\"입력\"}", "{\"a\":\"답\"}");
        var call = calls.findAll().stream().filter(c -> c.getPurpose().equals(purpose)).findFirst().orElseThrow();
        try {
            var content = contents.findById(call.getId()).orElseThrow();
            assertEquals("{\"q\":\"입력\"}", content.getInput());
            assertEquals("{\"a\":\"답\"}", content.getOutput());
            cleaner.clean();
            assertTrue(contents.findById(call.getId()).isPresent(), "보관 기간 안의 기록은 지우지 않아요");
        } finally {
            contents.deleteById(call.getId());
            calls.delete(call);
        }
    }
}
