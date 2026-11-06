package dev.hidly.javadda.note.data.repository;

import dev.hidly.javadda.note.data.entity.InterviewNote;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewNoteRepository extends JpaRepository<InterviewNote, Long> {
    List<InterviewNote> findAllByUserOrderBySavedAtDesc(User user);

    Optional<InterviewNote> findByUserAndSkill(User user, String skill);
}
