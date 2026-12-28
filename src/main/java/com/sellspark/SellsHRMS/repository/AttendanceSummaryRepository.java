package com.sellspark.SellsHRMS.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.sellspark.SellsHRMS.dto.attendance.MonthlySummaryDTO;
import com.sellspark.SellsHRMS.entity.AttendanceSummary;

import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

@Repository
public interface AttendanceSummaryRepository
                extends JpaRepository<AttendanceSummary, Long> {

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<AttendanceSummary> findByEmployeeIdAndAttendanceDate(
                        Long employeeId,
                        LocalDate date);

        @Query("SELECT a FROM AttendanceSummary a WHERE a.employee.id = :employeeId AND a.attendanceDate = :date")
        Optional<AttendanceSummary> findForRead(
                        @Param("employeeId") Long employeeId,
                        @Param("date") LocalDate date);

        @Query("SELECT a FROM AttendanceSummary a " +
                        "JOIN FETCH a.employee e " +
                        "JOIN FETCH e.department d " +
                        "WHERE a.organisation.id = :orgId " +
                        "AND a.attendanceDate BETWEEN :startDate AND :endDate " +
                        "ORDER BY a.attendanceDate DESC")
        List<AttendanceSummary> findWithEmployeeAndDepartmentByEmployeeIdAndDateRange(
                        @Param("orgId") Long orgId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

        @Query("""
                            SELECT s FROM AttendanceSummary s
                            JOIN FETCH s.employee e
                            LEFT JOIN FETCH e.department
                            WHERE s.organisation.id = :orgId
                            AND s.attendanceDate = :date
                            ORDER BY s.attendanceDate DESC
                        """)
        List<AttendanceSummary> findWithEmployeeAndDepartmentByOrgAndDate(
                        @Param("orgId") Long orgId,
                        @Param("date") LocalDate date);

        List<AttendanceSummary> findByOrganisationIdAndAttendanceDateOrderByAttendanceDateDesc(
                        Long organisationId,
                        LocalDate date);

        @Query("SELECT s FROM AttendanceSummary s " +
                        "WHERE s.organisation.id = :orgId " +
                        "AND s.attendanceDate IS NULL " +
                        "AND s.punchRecord IS NOT NULL " +
                        "AND DATE(s.punchRecord.punchIn) = :date")
        List<AttendanceSummary> findNullAttendanceDateByOrgAndPunchInDate(
                        @Param("orgId") Long orgId,
                        @Param("date") LocalDate date);

        List<AttendanceSummary> findByAttendanceDate(LocalDate attendanceDate);

        List<AttendanceSummary> findByEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        Long employeeId,
                        LocalDate startDate,
                        LocalDate endDate);

        List<AttendanceSummary> findByOrganisationIdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        Long organisationId,
                        LocalDate startDate,
                        LocalDate endDate);

        Long countByOrganisationIdAndAttendanceDate(Long organisationId, LocalDate date);

        @Query("SELECT COUNT(a) FROM AttendanceSummary a " +
                        "WHERE a.employee.id = :employeeId " +
                        "AND a.status = 'ABSENT' " +
                        "AND a.attendanceDate BETWEEN :startDate AND :endDate")
        Long countAbsencesByEmployeeAndMonth(
                        @Param("employeeId") Long employeeId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

        // ✅ Get monthly summary for organisation
        @Query("SELECT new com.sellspark.SellsHRMS.dto.attendance.MonthlySummaryDTO(" +
                        "a.employee.id, " +
                        "a.employee.firstName, " +
                        "a.employee.lastName, " +
                        "COUNT(CASE WHEN a.status = 'PRESENT' THEN 1 END), " +
                        "COUNT(CASE WHEN a.status = 'ABSENT' THEN 1 END), " +
                        "COUNT(CASE WHEN a.status = 'HALF_DAY' THEN 1 END), " +
                        "COUNT(CASE WHEN a.status = 'ON_LEAVE' THEN 1 END), " +
                        "SUM(a.workHours)) " +
                        "FROM AttendanceSummary a " +
                        "WHERE a.organisation.id = :orgId " +
                        "AND a.attendanceDate BETWEEN :startDate AND :endDate " +
                        "GROUP BY a.employee.id, a.employee.firstName, a.employee.lastName")
        List<MonthlySummaryDTO> getMonthlySummary(
                        @Param("orgId") Long orgId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate

        );

        @Modifying
        @Query("DELETE FROM AttendanceSummary a WHERE a.organisation.id = :orgId AND a.attendanceDate BETWEEN :start AND :end")
        int deleteByOrganisationAndDateRange(@Param("orgId") Long orgId,
                        @Param("start") LocalDate start,
                        @Param("end") LocalDate end);

        // Count present days for employee in a month
        @Query("SELECT COUNT(a) FROM AttendanceSummary a " +
                        "WHERE a.employee.id = :employeeId " +
                        "AND a.status IN ('PRESENT', 'HALF_DAY') " +
                        "AND YEAR(a.attendanceDate) = :year " +
                        "AND MONTH(a.attendanceDate) = :month")
        Long countPresentDaysByEmployeeAndMonth(
                        @Param("employeeId") Long employeeId,
                        @Param("year") int year,
                        @Param("month") int month);

        @Modifying
        @Transactional
        @Query("DELETE FROM AttendanceSummary a WHERE a.organisation.id = :orgId")
        void deleteByOrganisationId(@Param("orgId") Long orgId);

        @Query("SELECT a.employee.id, " +
                        "COALESCE(SUM(CASE WHEN a.status = 'HALF_DAY' THEN 0.5 ELSE 1.0 END), 0) " +
                        "FROM AttendanceSummary a " +
                        "WHERE a.organisation.id = :orgId " +
                        "AND a.attendanceDate BETWEEN :startDate AND :endDate " +
                        "AND a.status IN ('ON_LEAVE', 'HALF_DAY') " +
                        "GROUP BY a.employee.id")
        List<Object[]> sumLeaveLikeDaysByEmployee(
                        @Param("orgId") Long orgId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

}