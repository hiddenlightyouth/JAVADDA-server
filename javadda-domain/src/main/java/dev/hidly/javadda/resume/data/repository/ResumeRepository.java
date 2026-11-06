package dev.hidly.javadda.resume.data.repository;

import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeRepository extends JpaRepository<Resume, Long> {
    List<Resume> findAllByUserOrderByUploadedAtDescIdDesc(User user);

    Optional<Resume> findByIdAndUser(Long id, User user);

    Optional<Resume> findFirstByUserAndPrimaryTrue(User user);

    boolean existsByUserAndPrimaryTrue(User user);
}
