package dev.hidly.javadda.product.data.repository;

import dev.hidly.javadda.product.data.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
