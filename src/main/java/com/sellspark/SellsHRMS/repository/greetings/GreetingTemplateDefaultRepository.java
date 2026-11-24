package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateDefault;

public interface GreetingTemplateDefaultRepository extends JpaRepository<GreetingTemplateDefault, Long> {
    List<GreetingTemplateDefault> findAllByOccasionKeyAndActiveTrueOrderByVersionDesc(String occasionKey);

    Optional<GreetingTemplateDefault> findByIdAndOccasionKeyAndActiveTrue(Long id, String occasionKey);

    Optional<GreetingTemplateDefault> findByIdAndOccasionKey(Long id, String occasionKey);

    Optional<GreetingTemplateDefault> findTopByOccasionKeyAndActiveTrueOrderByVersionDesc(String occasionKey);
}
