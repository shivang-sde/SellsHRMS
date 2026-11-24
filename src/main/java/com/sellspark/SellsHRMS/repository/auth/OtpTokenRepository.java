package com.sellspark.SellsHRMS.repository.auth;

import java.util.Optional;
import java.util.List;

import com.sellspark.SellsHRMS.entity.auth.OtpToken;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OtpToken t WHERE t.identifier = :identifier AND t.purpose = :purpose "
            + "AND t.used = false ORDER BY t.createdAt DESC, t.id DESC")
    List<OtpToken> findUnusedByIdentifierAndPurposeForUpdate(
            @Param("identifier") String identifier, @Param("purpose") String purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OtpToken t WHERE t.identifier = :identifier AND t.purpose = :purpose "
            + "ORDER BY t.createdAt DESC, t.id DESC")
    List<OtpToken> findByIdentifierAndPurposeForUpdate(
            @Param("identifier") String identifier, @Param("purpose") String purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OtpToken t WHERE t.userId = :userId AND t.organisationId = :organisationId "
            + "AND t.purpose = :purpose AND t.used = false")
    List<OtpToken> findUnusedLoginTokensForUpdate(
            @Param("userId") Long userId,
            @Param("organisationId") Long organisationId,
            @Param("purpose") String purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OtpToken t WHERE t.challengeId = :challengeId AND t.userId = :userId "
            + "AND t.organisationId = :organisationId AND t.purpose = :purpose")
    Optional<OtpToken> findChallengeForUpdate(
            @Param("challengeId") String challengeId,
            @Param("userId") Long userId,
            @Param("organisationId") Long organisationId,
            @Param("purpose") String purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OtpToken t WHERE t.userId = :userId AND t.organisationId = :organisationId "
            + "AND t.purpose = :purpose ORDER BY t.createdAt DESC, t.id DESC")
    List<OtpToken> findLatestByUserAndPurposeForUpdate(
            @Param("userId") Long userId,
            @Param("organisationId") Long organisationId,
            @Param("purpose") String purpose);
}
