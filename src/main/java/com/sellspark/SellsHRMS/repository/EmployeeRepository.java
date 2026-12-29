package com.sellspark.SellsHRMS.repository;

import com.sellspark.SellsHRMS.dto.common.DropdownOption;
import com.sellspark.SellsHRMS.entity.Designation;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Employee.EmployeeStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

        Optional<Employee> findByEmployeeCode(String employeeCode);

        Optional<Employee> findByOrganisationIdAndEmployeeCode(Long organisationId, String employeeCode);

        boolean existsByOrganisationIdAndEmployeeCode(Long organisationId, String employeeCode);

        Optional<Employee> findByOrganisationIdAndBiometricId(Long organisationId, String biometricId);

        Optional<Employee> findByEmail(String email);

        List<Employee> findByDesignation(Designation designation);

        List<Employee> findByOrganisationIdAndDeletedFalse(Long orgId);

        List<Employee> findByOrganisationIdAndDeletedFalseOrderByIdDesc(Long orgId);

        List<Employee> findByOrganisationIdAndDeletedFalseAndStatus(Long orgId, EmployeeStatus status);

        List<Employee> findByOrganisationIdAndDeletedFalseAndStatusOrderByIdDesc(Long orgId,
                EmployeeStatus status);

        Optional<Employee> findByIdAndOrganisationId(Long id, Long organisationId);

        @EntityGraph(attributePaths = {
                "organisation",
                "department.organisation",
                "designation.organisation",
                "reportingTo.organisation"
        })
        Optional<Employee> findWithGreetingDetailsByIdAndOrganisationId(Long id, Long organisationId);

        @EntityGraph(attributePaths = {
                "organisation",
                "department.organisation",
                "designation.organisation",
                "reportingTo.organisation"
        })
        Optional<Employee> findFirstByOrganisationIdAndDeletedFalseAndStatusOrderByIdAsc(
                        Long organisationId, EmployeeStatus status);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT e FROM Employee e WHERE e.id = :id")
        Optional<Employee> findByIdForUpdate(@Param("id") Long id);

        List<Employee> findByReportingTo(Employee reportingTo);

        // Find all by organisation (excluding deleted)
        List<Employee> findByOrganisationIdAndDeleted(Long organisationId, boolean deleted);

        // Find by organisation and status
        List<Employee> findByOrganisationIdAndStatus(
                        Long organisationId,
                        Employee.EmployeeStatus status);

        // Find active employees by organisation
        List<Employee> findByOrganisationIdAndStatusAndDeleted(
                        Long organisationId,
                        Employee.EmployeeStatus status,
                        boolean deleted);

        List<Employee> findByStatusAndDeletedFalse(EmployeeStatus status);

        Optional<Employee> findByIdAndDeletedFalse(Long id);

        int countByOrganisationId(Long organisationId);

        @Query("SELECT COUNT(e) FROM Employee e WHERE e.organisation.id = :orgId AND e.deleted = false")
        long countByOrganisationIdAndDeletedFalse(@Param("orgId") Long orgId);

        @Query(value = "SELECT * FROM tbl_employee e " +
                        "WHERE e.organisation_id = :orgId " + // fixed
                        "AND e.status = 'ACTIVE' " +
                        "AND e.deleted = false " +
                        "AND ( " +
                        "    DAYOFYEAR(e.dob) BETWEEN DAYOFYEAR(:startDate) AND DAYOFYEAR(:endDate) " +
                        "    OR " +
                        "    (DAYOFYEAR(:startDate) > DAYOFYEAR(:endDate) AND " +
                        "     (DAYOFYEAR(e.dob) >= DAYOFYEAR(:startDate) OR " +
                        "      DAYOFYEAR(e.dob) <= DAYOFYEAR(:endDate))) " +
                        ")", nativeQuery = true)
        List<Employee> findUpcomingBirthdays(@Param("orgId") Long orgId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

        @Query(value = "SELECT * FROM tbl_employee e " +
                        "WHERE e.organisation_id = :orgId " + // fixed
                        "AND e.status = 'ACTIVE' " +
                        "AND e.deleted = false " + // added for consistency (recommended)
                        "AND ( " +
                        "    DAYOFYEAR(e.date_of_joining) BETWEEN DAYOFYEAR(:startDate) AND DAYOFYEAR(:endDate) " +
                        "    OR " +
                        "    (DAYOFYEAR(:startDate) > DAYOFYEAR(:endDate) AND " +
                        "     (DAYOFYEAR(e.date_of_joining) >= DAYOFYEAR(:startDate) OR " +
                        "      DAYOFYEAR(e.date_of_joining) <= DAYOFYEAR(:endDate))) " +
                        ")", nativeQuery = true)
        List<Employee> findUpcomingWorkAnniversaries(@Param("orgId") Long orgId,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate);

        /* dropdown for employee */
        @Query("""
                        SELECT new com.sellspark.SellsHRMS.dto.common.DropdownOption(
                        e.id,
                        CONCAT(e.firstName, ' ', e.lastName, '(', e.employeeCode, ')' )
                        )
                        FROM Employee e WHERE e.organisation.id = :orgId AND e.deleted = false

                        """)
        List<DropdownOption> findEmployeeDropdown(@Param("orgId") Long orgId);
}
