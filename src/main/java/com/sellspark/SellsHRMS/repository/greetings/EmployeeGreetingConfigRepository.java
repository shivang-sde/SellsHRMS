package com.sellspark.SellsHRMS.repository.greetings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.greetings.EmployeeGreetingConfig;

public interface EmployeeGreetingConfigRepository extends JpaRepository<EmployeeGreetingConfig, Long> {

    @EntityGraph(attributePaths = "employee")
    List<EmployeeGreetingConfig> findAllByOrganisation_Id(Long organisationId);

    @EntityGraph(attributePaths = "employee")
    List<EmployeeGreetingConfig> findAllByOrganisation_IdAndOccasionKey(Long organisationId, String occasionKey);

    @EntityGraph(attributePaths = "employee")
    List<EmployeeGreetingConfig> findAllByOrganisation_IdAndEmployee_Id(Long organisationId, Long employeeId);

    Optional<EmployeeGreetingConfig> findByOrganisation_IdAndEmployee_IdAndOccasionKey(
            Long organisationId, Long employeeId, String occasionKey);

    boolean existsByOrganisation_IdAndEmployee_IdAndOccasionKey(
            Long organisationId, Long employeeId, String occasionKey);
}
