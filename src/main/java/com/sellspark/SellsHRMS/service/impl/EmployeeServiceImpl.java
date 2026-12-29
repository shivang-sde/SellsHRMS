package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.dto.employee.AddressDTO;
import com.sellspark.SellsHRMS.dto.employee.EmployeeCreateRequest;
import com.sellspark.SellsHRMS.dto.employee.EmployeeDetailResponse;
import com.sellspark.SellsHRMS.dto.employee.EmployeeResponse;

import com.sellspark.SellsHRMS.entity.*;
import com.sellspark.SellsHRMS.entity.Employee.EmployeeStatus;
import com.sellspark.SellsHRMS.entity.Employee.EmploymentType;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.ResourceNotFoundException;
import com.sellspark.SellsHRMS.exception.core.HRMSException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.exception.organisation.OrganisationNotFoundException;
import com.sellspark.SellsHRMS.notification.enums.TargetRole;
import com.sellspark.SellsHRMS.notification.event.NotificationEventData;
import com.sellspark.SellsHRMS.notification.event.NotificationEventPublisher;
import com.sellspark.SellsHRMS.repository.*;

import com.sellspark.SellsHRMS.service.EmployeeService;
import com.sellspark.SellsHRMS.service.LeaveService;
import com.sellspark.SellsHRMS.service.UserService;
import com.sellspark.SellsHRMS.service.greetings.EmployeeGreetingOccasionService;
import com.sellspark.SellsHRMS.util.EmployeeHierarchyUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeServiceImpl implements EmployeeService {

    private final UserService userService;
    private final EmployeeRepository employeeRepo;
    private final UserDetailsServiceImpl userDetailsService;
    private final UserRepository userRepo;
    private final OrganisationRepository orgRepo;
    private final DepartmentRepository deptRepo;
    private final DesignationRepository desigRepo;
    private final RoleRepository roleRepo;
    private final LeaveService leaveService;
    private final EmployeeHierarchyUtil employeeHierarchyUtil;
    private final EmployeeGreetingOccasionService employeeGreetingOccasionService;

    private final NotificationEventPublisher notificationEventPublisher;

    @Override
    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest req) {

        Long orgId = req.getOrganisationId();
        Organisation org = orgRepo.findByIdForUpdate(orgId)
                .orElseThrow(() -> new HRMSException(
                        "Organisation not found.",
                        "ORG_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        // check emp limit
        long currentCount = employeeRepo.countByOrganisationIdAndDeletedFalse(orgId);

        if (org.getMaxEmployees() != null && currentCount >= org.getMaxEmployees()) {
            throw new HRMSException(
                    "Employee creation limit exceeded for organisation '" + org.getName() + "'. " +
                            "Please request to increase max employee limit.",
                    "ORG_EMPLOYEE_LIMIT_EXCEEDED",
                    HttpStatus.FORBIDDEN);
        }

        Designation desig = desigRepo.findById(req.getDesignationId())
                .orElseThrow(() -> new ResourceNotFoundException("Designation", "id ", req.getDesignationId()));

        Role orgRole = roleRepo.findById(desig.getRole().getId())
                .orElseThrow(() -> new HRMSException(
                        "Role not found with Id " + desig.getRole().getId() + ". " + "Please create a role first",
                        "ROLE_NOT_FOUND", HttpStatus.NOT_FOUND));

        // Generate Employee Code, skipping any code already used in this organisation
        String prefix = org.getEmpPrefix() != null ? org.getEmpPrefix() : "ORG";
        Integer padding = org.getPadding() != null ? org.getPadding() : 3;
        int nextSeq = (org.getEmpSequence() == null ? 1 : org.getEmpSequence() + 1);
        String empCode = String.format("%s%0" + padding + "d", prefix.toUpperCase(), nextSeq);
        while (employeeRepo.existsByOrganisationIdAndEmployeeCode(orgId, empCode)) {
            nextSeq++;
            empCode = String.format("%s%0" + padding + "d", prefix.toUpperCase(), nextSeq);
        }

        Employee emp = mapRequestToEntity(new Employee(), req, org);
        emp.setEmployeeCode(empCode); // setting up emp code;
        employeeRepo.save(emp);

        org.setEmpSequence(nextSeq);
        orgRepo.save(org);

        User user = userService.createEmpUser(
                emp.getId(),
                req.getWorkEmail(),
                req.getPassword(),
                orgRole.getName(), // system role for employees in all org it is not org dependednt instead it is
                                   // plateform dependednt and fix.
                req.getOrganisationId());

        notificationEventPublisher.publish(
                NotificationEventData.builder()
                        .orgId(orgId)
                        .eventCode("EMPLOYEE_CREATED")
                        .targetRole(TargetRole.EMPLOYEE)
                        .recipientEmail(emp.getEmail())
                        .recipientName(emp.getFullName())
                        .templateVariables(Map.of(
                                "employeeName", emp.getFullName(),
                                "employeeEmail", emp.getEmail(),
                                "employeePassword", req.getPassword(),
                                "employeeCode", emp.getEmployeeCode()))
                        .build());

        String ly = leaveService.getCurrentLeaveYear(req.getOrganisationId());
        leaveService.initializeLeaveBalancesForEmployee(emp.getId(), emp.getOrganisation().getId(), ly);
        employeeGreetingOccasionService.syncEmployee(emp.getId());

        return mapToResponse(emp);
    }

    @Override
    public EmployeeResponse update(Long id, EmployeeCreateRequest req) {
        Employee emp = employeeRepo.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));

        User user = userService.findByEmail(emp.getEmail());

        log.info("user updating {} with status {}", user.getEmail(), user.getIsActive());

        EmployeeStatus newStatus = EmployeeStatus.valueOf(req.getStatus());

        if (newStatus == EmployeeStatus.INACTIVE
                || newStatus == EmployeeStatus.TERMINATED
                || newStatus == EmployeeStatus.EXIT) {
            userService.deactivateUser(user.getId());

        } else if (newStatus == EmployeeStatus.ACTIVE) {
            userService.activateUser(user.getId());

        }

        log.info("user updating {} with status {}", user.getEmail(), user.getIsActive());
        mapRequestToEntity(emp, req);
        employeeRepo.save(emp);
        employeeGreetingOccasionService.syncEmployee(emp.getId());

        // Update user's org role if designation changed
        if (emp.getDesignation() != null && emp.getDesignation().getRole() != null) {
            user.setOrgRole(emp.getDesignation().getRole());
            userRepo.save(user); // make sure this persists
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName().equalsIgnoreCase(user.getEmail())) {
            UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
            UsernamePasswordAuthenticationToken newAuth = new UsernamePasswordAuthenticationToken(userDetails,
                    auth.getCredentials(), userDetails.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(newAuth);
            log.debug("Refreshed authorities for currently logged-in user {}", user.getEmail());
        }

        return mapToResponse(emp);
    }

    @Override
    public List<EmployeeResponse> getAll(Long orgId) {
        List<Employee> employess = employeeRepo.findByOrganisationIdAndDeletedFalseOrderByIdDesc(orgId);
        return employess.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public EmployeeDetailResponse getById(Long id) {
        Employee target = employeeRepo.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));

        return mapToDetailResponse(target);
    }

    public EmployeeDetailResponse getByIdAndOrg(Long id, Long orgId) {
        var emp = employeeRepo.findByIdAndOrganisationId(id, orgId).orElse(null);
        if (emp == null)
            return null;
        return mapToDetailResponse(emp);
    }

    @Override
    public List<EmployeeResponse> findUpcomingBirthdays(Long orgId, LocalDate startDate, LocalDate endDate) {
        log.info("Fetching upcoming birthdays for orgId={} from {} to {}", orgId, startDate, endDate);
        List<Employee> employees = employeeRepo.findUpcomingBirthdays(orgId, startDate, endDate);
        return employees.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    public List<EmployeeResponse> findUpcomingWorkAnniversaries(Long orgId, LocalDate startDate, LocalDate endDate) {
        log.info("Fetching upcoming anniversaries for orgId={} from {} to {}", orgId, startDate, endDate);
        List<Employee> employees = employeeRepo.findUpcomingWorkAnniversaries(orgId, startDate, endDate);
        return employees.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    public List<EmployeeResponse> getSubordinates(Long managerId, Long organisationId) {
        Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(managerId);
        List<Employee> employees = employeeRepo.findAllById(subordinateIds);
        return employees.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    public boolean isSubordinate(Long managerId, Long targetId) {
        Set<Long> subordinateIds = employeeHierarchyUtil.getAllSubordinateIds(managerId);
        return subordinateIds.contains(targetId);
    }

    // @Override
    // public Employee getDetailEmpById(Long id) {
    // Employee emp = employeeRepo.findByIdAndDeletedFalse(id).orElseThrow(() -> new
    // RuntimeException("Employee not found"));
    // return emp;
    // }

    @Override
    public void softDelete(Long id) {
        Employee emp = employeeRepo.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        emp.setDeleted(true);
        emp.setStatus(EmployeeStatus.INACTIVE);
        employeeRepo.save(emp);
        employeeGreetingOccasionService.syncEmployee(emp.getId());
    }

    @Override
    public EmployeeResponse updateStatus(Long id, String status) {

        Employee emp = employeeRepo.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));

        User user = userService.findByEmail(emp.getEmail());

        EmployeeStatus newStatus = Arrays.stream(EmployeeStatus.values())
                .filter(s -> s.name().equalsIgnoreCase(status))
                .findFirst()
                .orElseThrow(() -> new InvalidOperationException("Invalid employee status: " + status));

        if (user != null) {
            if (newStatus == EmployeeStatus.ACTIVE) {
                userService.activateUser(user.getId());
            } else {
                userService.deactivateUser(user.getId());
            }
        }

        emp.setStatus(newStatus);
        employeeRepo.save(emp);
        employeeGreetingOccasionService.syncEmployee(emp.getId());

        return mapToResponse(emp);
    }

    // ================ Mapping Layer =================

    private Employee mapRequestToEntity(Employee emp, EmployeeCreateRequest req) {
        Organisation organisation = orgRepo.findById(req.getOrganisationId())
                .orElseThrow(() -> new OrganisationNotFoundException(req.getOrganisationId()));
        return mapRequestToEntity(emp, req, organisation);
    }

    private Employee mapRequestToEntity(Employee emp, EmployeeCreateRequest req, Organisation organisation) {

        // Basic
        emp.setFirstName(req.getFirstName());
        emp.setLastName(req.getLastName());
        emp.setEmail(req.getWorkEmail());
        emp.setPhone(req.getPhone());
        emp.setDob(req.getDob());
        emp.setPhotoUrl(req.getPhotoUrl());

        // IDENTITY DOCUMENTS
        emp.setAadharNumber(req.getAadharNumber());
        emp.setPanNumber(req.getPanNumber());
        emp.setUanNumber(req.getUanNumber());

        emp.setGender(Employee.Gender.valueOf(req.getGender()));
        emp.setEmploymentType(EmploymentType.valueOf(req.getEmploymentType()));
        emp.setStatus(EmployeeStatus.valueOf(req.getStatus()));

        emp.setDateOfJoining(req.getDateOfJoining());
        emp.setDateOfExit(req.getDateOfExit());

        // Personal
        emp.setFatherName(req.getFatherName());
        emp.setPersonalEmail(req.getPersonalEmail());
        emp.setAlternatePhone(req.getAlternatePhone());
        emp.setNationality(req.getNationality());
        emp.setMaritalStatus(req.getMaritalStatus());
        emp.setReferenceName(req.getReferenceName());
        emp.setReferencePhone(req.getReferencePhone());

        // Photo upload will be implemented separately
        // emp.setPhotoUrl(...);

        // Address
        if (req.getLocalAddress() != null)
            emp.setLocalAddress(mapAddress(req.getLocalAddress()));

        if (req.getPermanentAddress() != null)
            emp.setPermanentAddress(mapAddress(req.getPermanentAddress()));

        // Organisation
        emp.setOrganisation(organisation);

        // Department
        if (req.getDepartmentId() != null)
            emp.setDepartment(
                    deptRepo.findById(req.getDepartmentId()).orElse(null));

        // Designation
        if (req.getDesignationId() != null)
            emp.setDesignation(
                    desigRepo.findById(req.getDesignationId()).orElse(null));

        // Reporting To
        if (req.getReportingToId() != null)
            emp.setReportingTo(
                    employeeRepo.findById(req.getReportingToId()).orElse(null));

        // if (req.getDataVisibility() != null) {
        // emp.setDataVisibility(Employee.DataVisibility.valueOf(req.getDataVisibility().toUpperCase()));
        // } else if (emp.getDataVisibility() == null) {
        // emp.setDataVisibility(Employee.DataVisibility.SELF);
        // }

        // Salary (quick field)
        // emp.setSalary(req);

        // shiftId will be handled in EmployeeShift module

        return emp;
    }

    private Address mapAddress(AddressDTO dto) {
        return Address.builder()
                .line1(dto.getAddressLine1())
                .line2(dto.getAddressLine2())
                .city(dto.getCity())
                .state(dto.getState())
                .country(dto.getCountry())
                .pincode(dto.getPincode())
                .build();
    }

    private EmployeeResponse mapToResponse(Employee emp) {
        Optional<User> userOpt = userRepo.findByEmail(emp.getEmail());
        User user = userOpt.orElseThrow(() -> new RuntimeException("User not found for employee " + emp.getEmail()));
        EmployeeResponse res = new EmployeeResponse();

        res.setId(emp.getId());
        res.setUserId(user.getId());
        res.setEmployeeCode(emp.getEmployeeCode());
        res.setFullName(emp.getFirstName() + " " + emp.getLastName());
        res.setFirstName(emp.getFirstName());
        res.setLastName(emp.getLastName());
        res.setEmail(emp.getEmail());
        res.setPersonalEmail(emp.getPersonalEmail());
        res.setPhone(emp.getPhone());
        res.setAlternatePhone(emp.getAlternatePhone());
        res.setPhotoUrl(emp.getPhotoUrl());
        res.setFatherName(emp.getFatherName());
        res.setNationality(emp.getNationality());
        res.setMaritalStatus(emp.getMaritalStatus());
        res.setReferenceName(emp.getReferenceName());
        res.setReferencePhone(emp.getReferencePhone());

        res.setAadharNumber(emp.getAadharNumber());
        res.setPanNumber(emp.getPanNumber());
        res.setUanNumber(emp.getUanNumber());

        if (emp.getGender() != null) {
            res.setGender(emp.getGender().name());
        }
        if (emp.getStatus() != null) {
            res.setStatus(emp.getStatus().name());
        }
        if (emp.getDob() != null) {
            res.setDob(emp.getDob());
        }
        if (emp.getDateOfJoining() != null) {
            res.setDoj(emp.getDateOfJoining());
            res.setDateOfJoining(emp.getDateOfJoining());
        }
        if (emp.getDateOfExit() != null) {
            res.setDateOfExit(emp.getDateOfExit());
        }
        if (emp.getEmploymentType() != null) {
            res.setEmploymentType(emp.getEmploymentType().name());
        }

        if (emp.getOrganisation() != null) {
            res.setOrganisation(emp.getOrganisation().getName());
        }

        if (emp.getDepartment() != null) {
            res.setDepartment(emp.getDepartment().getName());
            res.setDepartmentId(emp.getDepartment().getId());
        }

        if (emp.getDesignation() != null) {
            res.setDesignation(emp.getDesignation().getTitle());
            res.setDesignationId(emp.getDesignation().getId());

            if (emp.getDesignation().getRole() != null) {
                res.setRole(emp.getDesignation().getRole().getName());
            }
        }

        if (emp.getReportingTo() != null) {
            res.setReportingToId(emp.getReportingTo().getId());
            res.setReportingToName(emp.getReportingTo().getFirstName() + " "
                    + emp.getReportingTo().getLastName() + " ( " + emp.getReportingTo().getEmployeeCode() + " )");
        }

        if (emp.getLocalAddress() != null) {
            res.setLocalAddress(mapAddressToDTO(emp.getLocalAddress()));
        }

        if (emp.getPermanentAddress() != null) {
            res.setPermanentAddress(mapAddressToDTO(emp.getPermanentAddress()));
        }

        return res;
    }

    private EmployeeDetailResponse mapToDetailResponse(Employee emp) {

        EmployeeDetailResponse res = new EmployeeDetailResponse();

        res.setId(emp.getId());
        res.setEmployeeCode(emp.getEmployeeCode());
        res.setFirstName(emp.getFirstName());
        res.setLastName(emp.getLastName());
        res.setFullName(emp.getFirstName() + " " + emp.getLastName());
        res.setEmail(emp.getEmail());
        res.setPersonalEmail(emp.getPersonalEmail());
        res.setPhone(emp.getPhone());
        res.setPhotoUrl(emp.getPhotoUrl() != null ? emp.getPhotoUrl() : "");
        res.setFatherName(emp.getFatherName());
        res.setMaritalStatus(emp.getMaritalStatus());
        res.setNationality(emp.getNationality());

        // IDENTITY DOCUMENTS
        res.setAadharNumber(emp.getAadharNumber());
        res.setPanNumber(emp.getPanNumber());
        res.setUanNumber(emp.getUanNumber());

        if (emp.getAlternatePhone() != null) {
            res.setAlternatePhone(emp.getAlternatePhone());
        }

        if (emp.getReferenceName() != null)
            res.setReferenceName(emp.getReferenceName());

        if (emp.getReferencePhone() != null)
            res.setReferencePhone(emp.getReferencePhone());

        res.setStatus(emp.getStatus().name());
        res.setEmploymentType(emp.getEmploymentType().name());
        res.setGender(emp.getGender().name());

        if (emp.getDob() != null)
            res.setDob(emp.getDob().toString());

        if (emp.getDateOfJoining() != null) {
            res.setDateOfJoining(emp.getDateOfJoining().toString());
        }

        if (emp.getDateOfExit() != null) {
            res.setDateOfExit(emp.getDateOfExit().toString());
        }

        if (emp.getDepartment() != null) {
            res.setDepartment(emp.getDepartment().getName());
            res.setDepartmentId(emp.getDepartment().getId());
        }

        if (emp.getDesignation() != null) {
            res.setDesignation(emp.getDesignation().getTitle());
            res.setDesignationId(emp.getDesignation().getId());

            if (emp.getDesignation().getRole() != null)
                res.setRole(emp.getDesignation().getRole().getName());
        }

        res.setOrganisation(emp.getOrganisation().getName());

        if (emp.getReportingTo() != null) {
            res.setReportingToName(emp.getReportingTo().getFirstName() + " " + emp.getReportingTo().getLastName() + " "
                    + "( " + emp.getReportingTo().getEmployeeCode() + " )");
            res.setReportingToId(emp.getReportingTo().getId());
        }

        if (emp.getLocalAddress() != null)
            res.setLocalAddress(mapAddressToDTO(emp.getLocalAddress()));

        if (emp.getPermanentAddress() != null)
            res.setPermanentAddress(mapAddressToDTO(emp.getPermanentAddress()));

        return res;
    }

    private AddressDTO mapAddressToDTO(Address a) {
        AddressDTO dto = new AddressDTO();
        dto.setAddressLine1(a.getLine1());
        dto.setAddressLine2(a.getLine2());
        dto.setCity(a.getCity());
        dto.setState(a.getState());
        dto.setCountry(a.getCountry());
        dto.setPincode(a.getPincode());
        return dto;
    }

}
