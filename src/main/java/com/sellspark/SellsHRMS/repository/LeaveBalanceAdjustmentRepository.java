package com.sellspark.SellsHRMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sellspark.SellsHRMS.entity.LeaveBalanceAdjustment;

public interface LeaveBalanceAdjustmentRepository extends JpaRepository<LeaveBalanceAdjustment, Long> {

    List<LeaveBalanceAdjustment> findByEmployeeLeaveBalanceIdOrderByPerformedAtDescIdDesc(Long balanceId);

    @Query("SELECT a FROM LeaveBalanceAdjustment a WHERE a.organisationId = :orgId "
            + "AND (:employeeId IS NULL OR a.employeeId = :employeeId) "
            + "AND (:leaveTypeId IS NULL OR a.leaveTypeId = :leaveTypeId) "
            + "AND (:leaveYear IS NULL OR a.leaveYear = :leaveYear) "
            + "ORDER BY a.performedAt DESC, a.id DESC")
    List<LeaveBalanceAdjustment> search(@Param("orgId") Long orgId,
            @Param("employeeId") Long employeeId,
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("leaveYear") String leaveYear);
}
