package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasionCatalog;

public interface GreetingOccasionCatalogRepository extends JpaRepository<GreetingOccasionCatalog, Long> {
    List<GreetingOccasionCatalog> findAllByActiveTrueOrderByOccasionNameAsc();

    Optional<GreetingOccasionCatalog> findByIdAndActiveTrue(Long id);

    Optional<GreetingOccasionCatalog> findByOccasionKey(String occasionKey);

    boolean existsByOccasionKey(String occasionKey);
}
