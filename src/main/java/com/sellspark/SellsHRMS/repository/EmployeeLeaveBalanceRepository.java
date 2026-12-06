package com.sellspark.SellsHRMS.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.EmployeeLeaveBalance;
import com.sellspark.SellsHRMS.entity.LeaveType;

public interface EmployeeLeaveBalanceRepository extends JpaRepository<EmployeeLeaveBalance, Long> {

    Optional<EmployeeLeaveBalance> findByEmployeeAndLeaveTypeAndLeaveYear(Employee employee,
            LeaveType leaveType,
            String leaveYear);

    /** Serializes concurrent approvals/cancellations that touch the same balance row. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM EmployeeLeaveBalance b WHERE b.employee = :employee " +
            "AND b.leaveType = :leaveType AND b.leaveYear = :leaveYear")
    Optional<EmployeeLeaveBalance> findByEmployeeAndLeaveTypeAndLeaveYearForUpdate(
            @Param("employee") Employee employee,
            @Param("leaveType") LeaveType leaveType,
            @Param("leaveYear") String leaveYear);

    /** Locks a single balance row by id for administrative adjustments. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM EmployeeLeaveBalance b WHERE b.id = :id")
    Optional<EmployeeLeaveBalance> findByIdForUpdate(@Param("id") Long id);

    List<EmployeeLeaveBalance> findByEmployeeAndLeaveYear(Employee employee, String leaveYear);

    Optional<EmployeeLeaveBalance> findTopByEmployeeIdAndLeaveTypeIdOrderByIdDesc(Long empId, Long leaveTypeId);

    // Get all balances for an employee in a financial year
    List<EmployeeLeaveBalance> findByEmployeeIdAndLeaveYear(Long empId, String fy);

    List<EmployeeLeaveBalance> findByOrganisationIdAndLeaveYearAndLeaveType_IsActiveTrue(Long orgId, String leaveYear);

    // Get all balances for an organization
    List<EmployeeLeaveBalance> findByOrganisationIdAndLeaveType_IsActiveTrue(Long orgId);

    Optional<EmployeeLeaveBalance> findByEmployeeIdAndLeaveTypeIdAndLeaveYear(Long employeeId,
            Long leaveTypeId,
            String leaveYear);

    // Get balances for leave type
    List<EmployeeLeaveBalance> findByLeaveTypeId(Long leaveTypeId);

    List<EmployeeLeaveBalance> findByOrganisationIdAndLeaveYear(Long orgId, String leaveYear);

    @Query("SELECT DISTINCT b.leaveYear FROM EmployeeLeaveBalance b " +
            "WHERE b.organisation.id = :orgId AND b.leaveYear IS NOT NULL AND b.leaveYear <> ''")
    List<String> findDistinctLeaveYearsByOrganisationId(@Param("orgId") Long orgId);
}
