package dev.hidly.javadda.github.data.repository;

import dev.hidly.javadda.github.data.entity.GithubConnection;
import dev.hidly.javadda.user.data.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GithubConnectionRepository extends JpaRepository<GithubConnection, Long> {
    Optional<GithubConnection> findByUser(User user);

    void deleteByUser(User user);
}
