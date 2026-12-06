package com.sellspark.SellsHRMS.repository.greetings;

import java.util.Collection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrence;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;

import jakarta.persistence.LockModeType;

public interface GreetingOccurrenceRepository extends JpaRepository<GreetingOccurrence, Long> {
    @EntityGraph(attributePaths = "occasion")
    @Query("""
            select o from GreetingOccurrence o
            where o.organisation.id = :organisationId
              and o.subjectEmployeeId is null
            order by o.scheduledAtUtc asc
            """)
    List<GreetingOccurrence> findAllOrgWideByOrganisation_IdOrderByScheduledAtUtcAsc(
            @Param("organisationId") Long organisationId);

    Optional<GreetingOccurrence> findByIdAndOrganisation_Id(Long id, Long organisationId);

    @EntityGraph(attributePaths = { "organisation", "occasion" })
    Optional<GreetingOccurrence> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = { "organisation", "occasion" })
    Optional<GreetingOccurrence> findWithDetailsByIdAndOrganisation_Id(Long id, Long organisationId);

    @Query("""
            select o from GreetingOccurrence o
            where o.organisation.id = :organisationId
              and o.occasion.id = :occasionId
              and o.occurrenceYear = :occurrenceYear
              and o.subjectEmployeeId is null
            """)
    Optional<GreetingOccurrence> findByOrganisation_IdAndOccasion_IdAndOccurrenceYear(
            @Param("organisationId") Long organisationId,
            @Param("occasionId") Long occasionId,
            @Param("occurrenceYear") Integer occurrenceYear);

    Optional<GreetingOccurrence> findByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeId(
            Long organisationId, Long occasionId, Integer occurrenceYear, Long subjectEmployeeId);

    List<GreetingOccurrence> findAllByOrganisation_IdAndOccasion_IdAndSubjectEmployeeIdAndOccurrenceYearGreaterThanEqualOrderByOccurrenceYearAsc(
            Long organisationId, Long occasionId, Long subjectEmployeeId, Integer occurrenceYear);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "occasion")
    @Query("""
            select o from GreetingOccurrence o
            where o.organisation.id = :organisationId
              and o.occasion.id = :occasionId
              and o.occurrenceYear = :occurrenceYear
              and o.subjectEmployeeId is null
            """)
    Optional<GreetingOccurrence> findForUpdateByOrganisationOccasionAndYear(
            @Param("organisationId") Long organisationId,
            @Param("occasionId") Long occasionId,
            @Param("occurrenceYear") Integer occurrenceYear);

    boolean existsByOrganisation_IdAndOccasion_IdAndOccurrenceYearAndSubjectEmployeeIdIsNull(
            Long organisationId, Long occasionId, Integer occurrenceYear);

    boolean existsByOrganisation_IdAndOccasion_IdAndOccurrenceYear(
            Long organisationId, Long occasionId, Integer occurrenceYear);

    @EntityGraph(attributePaths = { "organisation", "occasion" })
    @Query("""
            select o from GreetingOccurrence o
            where o.status in :statuses
              and o.scheduledAtUtc <= :dueAtUtc
              and o.occasion.enabled = true
            order by o.scheduledAtUtc asc, o.id asc
            """)
    List<GreetingOccurrence> findDueForDelivery(
            @Param("statuses") Collection<GreetingOccurrenceStatus> statuses,
            @Param("dueAtUtc") LocalDateTime dueAtUtc);
}
