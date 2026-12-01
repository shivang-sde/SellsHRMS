package com.sellspark.SellsHRMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.LeaveReconciliationAudit;

public interface LeaveReconciliationAuditRepository extends JpaRepository<LeaveReconciliationAudit, Long> {

    List<LeaveReconciliationAudit> findByOrganisationIdAndLeaveYearOrderByRepairedAtDesc(Long organisationId,
            String leaveYear);
}
