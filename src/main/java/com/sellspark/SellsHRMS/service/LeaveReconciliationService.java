package com.sellspark.SellsHRMS.service;

import java.util.List;
import java.util.Optional;

import com.sellspark.SellsHRMS.dto.leave.reconciliation.InvariantViolation;
import com.sellspark.SellsHRMS.dto.leave.reconciliation.ReconciliationReport;
import com.sellspark.SellsHRMS.entity.LeaveReconciliationAudit;

/**
 * Tripwire for the leave/attendance invariants I1-I7. Reconciliation is
 * read-only; repairs only happen through {@link #heal} with an explicit admin
 * action so bugs stay visible.
 */
public interface LeaveReconciliationService {

    ReconciliationReport reconcile(Long organisationId, String leaveYear);

    List<ReconciliationReport> reconcileAll(Long organisationId);

    Optional<InvariantViolation> checkBalance(Long employeeId, Long leaveTypeId, String leaveYear);

    List<LeaveReconciliationAudit> heal(Long organisationId, String leaveYear, Long actorUserId);
}
