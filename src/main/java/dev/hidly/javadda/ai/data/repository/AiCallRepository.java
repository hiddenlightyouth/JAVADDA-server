package dev.hidly.javadda.ai.data.repository;

import dev.hidly.javadda.ai.data.entity.AiCall;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiCallRepository extends JpaRepository<AiCall, Long> {
}
