package com.sellspark.SellsHRMS.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sellspark.SellsHRMS.entity.LeaveAccrualRun;

import jakarta.persistence.LockModeType;

public interface LeaveAccrualRunRepository extends JpaRepository<LeaveAccrualRun, Long> {

    Optional<LeaveAccrualRun> findByOrganisationIdAndLeaveYearAndPeriod(Long organisationId, String leaveYear,
            String period);

    /** Policy changes must not create a second accrual for the same organisation and month. */
    Optional<LeaveAccrualRun> findByOrganisationIdAndPeriod(Long organisationId, String period);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM LeaveAccrualRun r WHERE r.id = :id")
    Optional<LeaveAccrualRun> findByIdForUpdate(@Param("id") Long id);
}
