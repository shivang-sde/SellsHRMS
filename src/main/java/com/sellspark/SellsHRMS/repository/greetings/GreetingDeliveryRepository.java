package com.sellspark.SellsHRMS.repository.greetings;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sellspark.SellsHRMS.entity.greetings.GreetingDelivery;
import com.sellspark.SellsHRMS.entity.greetings.GreetingDeliveryStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccurrenceStatus;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;

public interface GreetingDeliveryRepository extends JpaRepository<GreetingDelivery, Long> {
    List<GreetingDelivery> findAllByOrganisation_IdAndOccurrence_Id(Long organisationId, Long occurrenceId);

    Optional<GreetingDelivery> findByOrganisation_IdAndOccurrence_IdAndEmployee_Id(Long organisationId,
            Long occurrenceId, Long employeeId);

    Optional<GreetingDelivery> findByOrganisation_IdAndOccurrence_IdAndEmployee_IdAndAudience(
            Long organisationId, Long occurrenceId, Long employeeId, GreetingTemplateAudience audience);

    Optional<GreetingDelivery> findByIdAndOrganisation_Id(Long id, Long organisationId);

    boolean existsByOrganisation_IdAndOccurrence_IdAndEmployee_Id(Long organisationId, Long occurrenceId,
            Long employeeId);

    boolean existsByOrganisation_IdAndOccurrence_IdAndEmployee_IdAndAudience(Long organisationId, Long occurrenceId,
            Long employeeId, GreetingTemplateAudience audience);

    @Query("""
            select d from GreetingDelivery d
            join fetch d.employee
            where d.id = :id and d.organisation.id = :organisationId
            """)
    Optional<GreetingDelivery> findWithEmployeeByIdAndOrganisation_Id(
            @Param("id") Long id, @Param("organisationId") Long organisationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update GreetingDelivery d
               set d.status = :target,
                   d.attemptCount = d.attemptCount + 1,
                   d.claimToken = :claimToken,
                   d.processingStartedAt = :now,
                   d.claimExpiresAt = :expiresAt,
                   d.failureCode = null,
                   d.updatedAt = :now
             where d.id = :deliveryId
               and d.organisation.id = :organisationId
               and d.status in :claimableStatuses
               and d.claimExpiresAt is null
               and (d.nextAttemptAt is null or d.nextAttemptAt <= :now)
               and d.occurrence.id in (
                   select o.id from GreetingOccurrence o
                   where o.status in :occurrenceStatuses
                     and o.scheduledAtUtc <= :dueAtUtc
                     and o.occasion.enabled = true)
            """)
    int claim(@Param("organisationId") Long organisationId,
            @Param("deliveryId") Long deliveryId,
            @Param("target") GreetingDeliveryStatus target,
            @Param("claimableStatuses") Collection<GreetingDeliveryStatus> claimableStatuses,
            @Param("occurrenceStatuses") Collection<GreetingOccurrenceStatus> occurrenceStatuses,
            @Param("claimToken") String claimToken,
            @Param("now") LocalDateTime now,
            @Param("dueAtUtc") LocalDateTime dueAtUtc,
            @Param("expiresAt") LocalDateTime expiresAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update GreetingDelivery d
               set d.status = :target,
                   d.sentAt = :now,
                   d.failureCode = null,
                   d.claimToken = null,
                   d.claimExpiresAt = null,
                   d.updatedAt = :now
             where d.id = :deliveryId
               and d.organisation.id = :organisationId
               and d.status = :currentStatus
               and d.claimToken = :claimToken
            """)
    int completeSuccessfully(@Param("organisationId") Long organisationId,
            @Param("deliveryId") Long deliveryId,
            @Param("target") GreetingDeliveryStatus target,
            @Param("currentStatus") GreetingDeliveryStatus currentStatus,
            @Param("claimToken") String claimToken,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update GreetingDelivery d
               set d.status = :target,
                   d.failureCode = :failureCode,
                   d.claimToken = null,
                   d.claimExpiresAt = null,
                   d.updatedAt = :now
             where d.id = :deliveryId
               and d.organisation.id = :organisationId
               and d.status = :currentStatus
               and d.claimToken = :claimToken
            """)
    int completeUnsuccessfully(@Param("organisationId") Long organisationId,
            @Param("deliveryId") Long deliveryId,
            @Param("target") GreetingDeliveryStatus target,
            @Param("currentStatus") GreetingDeliveryStatus currentStatus,
            @Param("claimToken") String claimToken,
            @Param("failureCode") String failureCode,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update GreetingDelivery d
               set d.status = :target,
                   d.failureCode = :failureCode,
                   d.claimToken = null,
                   d.claimExpiresAt = null,
                   d.updatedAt = :now
             where d.status = :currentStatus
               and d.claimExpiresAt is not null
               and d.claimExpiresAt < :now
            """)
    int expireLeases(@Param("target") GreetingDeliveryStatus target,
            @Param("failureCode") String failureCode,
            @Param("currentStatus") GreetingDeliveryStatus currentStatus,
            @Param("now") LocalDateTime now);

    /**
     * Discovers eligible delivery references (organisation ID, delivery ID) for
     * bounded batch processing, without loading full entity graphs.
     */
    @Query("""
            select d.organisation.id, d.id from GreetingDelivery d
            where d.status in :statuses
              and d.occurrence.id in (
                  select o.id from GreetingOccurrence o
                  where o.status in :occurrenceStatuses
                    and o.scheduledAtUtc <= :dueAtUtc
                    and o.occasion.enabled = true)
              and (d.nextAttemptAt is null or d.nextAttemptAt <= :now)
              and d.claimExpiresAt is null
            order by d.createdAt asc
            """)
    List<Object[]> findEligibleForClaimRefs(
            @Param("statuses") Collection<GreetingDeliveryStatus> statuses,
            @Param("occurrenceStatuses") Collection<GreetingOccurrenceStatus> occurrenceStatuses,
            @Param("now") LocalDateTime now,
            @Param("dueAtUtc") LocalDateTime dueAtUtc,
            Pageable pageable);

    /**
     * Loads a delivery with its organisation, occurrence, and occasion eagerly
     * fetched, for reading template snapshot data within the claim transaction.
     */
    @Query("""
            select d from GreetingDelivery d
            join fetch d.organisation
            join fetch d.occurrence o
            join fetch o.occasion
            where d.id = :id and d.organisation.id = :organisationId
            """)
    Optional<GreetingDelivery> findWithOccasionAndCatalogForClaim(
            @Param("id") Long id, @Param("organisationId") Long organisationId);

    /**
     * Atomically transitions a claimed PROCESSING delivery to RETRYING with a
     * bounded nextAttemptAt, releasing the claim token. Verified by claim token
     * so a stale or competing claim cannot overwrite the transition.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update GreetingDelivery d
               set d.status = :target,
                   d.failureCode = :failureCode,
                   d.nextAttemptAt = :nextAttemptAt,
                   d.claimToken = null,
                   d.claimExpiresAt = null,
                   d.updatedAt = :now
             where d.id = :deliveryId
               and d.organisation.id = :organisationId
               and d.status = :currentStatus
               and d.claimToken = :claimToken
            """)
    int completeAndScheduleRetry(
            @Param("organisationId") Long organisationId,
            @Param("deliveryId") Long deliveryId,
            @Param("target") GreetingDeliveryStatus target,
            @Param("currentStatus") GreetingDeliveryStatus currentStatus,
            @Param("failureCode") String failureCode,
            @Param("nextAttemptAt") LocalDateTime nextAttemptAt,
            @Param("claimToken") String claimToken,
            @Param("now") LocalDateTime now);

    /**
     * Loads deliveries for an occurrence with employee eagerly fetched, for
     * tenant-scoped delivery visibility.
     */
    @Query("""
            select d from GreetingDelivery d
            join fetch d.employee
            where d.organisation.id = :organisationId
              and d.occurrence.id = :occurrenceId
            order by d.createdAt asc
            """)
    List<GreetingDelivery> findByOrganisationAndOccurrenceWithEmployee(
            @Param("organisationId") Long organisationId,
            @Param("occurrenceId") Long occurrenceId);

    /**
     * Groups delivery counts by status for an organisation, for tenant-scoped
     * operational reporting.
     */
    @Query("""
            select d.status, count(d) from GreetingDelivery d
            where d.organisation.id = :organisationId
            group by d.status
            """)
    List<Object[]> countByOrganisationIdGroupByStatus(@Param("organisationId") Long organisationId);
}
