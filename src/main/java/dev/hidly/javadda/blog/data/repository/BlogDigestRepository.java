package dev.hidly.javadda.blog.data.repository;

import dev.hidly.javadda.blog.data.entity.BlogDigest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BlogDigestRepository extends JpaRepository<BlogDigest, String> {
    @EntityGraph(attributePaths = "posts")
    List<BlogDigest> findAllByOrderByDisplayOrderAsc();
}
