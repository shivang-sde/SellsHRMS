package com.sellspark.SellsHRMS.service.impl;

import com.sellspark.SellsHRMS.dto.mapper.DtoMapper;
import com.sellspark.SellsHRMS.dto.organisation.*;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationAdmin;
import com.sellspark.SellsHRMS.repository.DepartmentRepository;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.repository.OrganisationAdminRepository;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.security.CurrentUserAccess;
import com.sellspark.SellsHRMS.service.OrganisationModuleService;
import com.sellspark.SellsHRMS.service.OrganisationService;
import com.sellspark.SellsHRMS.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.service.OrganisationPolicyService;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class OrganisationServiceImpl implements OrganisationService {

    private static final List<String> DEFAULT_HRMS_MODULES = List.of("ORG_STRUCTURE", "ROLE_PERMISSION", "EMPLOYEE",
            "ATTENDANCE", "LEAVE", "HOLIDAY", "ORG_POLICY");

    private final OrganisationModuleService organisationModuleService;

    private final OrganisationRepository organisationRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final OrganisationAdminRepository adminRepo;
    private final DtoMapper mapper;
    private final UserService userService;
    private final OrganisationPolicyService organisationPolicyService;

    @Override
    public OrganisationDTO create(OrganisationDTO dto) {
        // Phase 5.7-B3:
        // - Anonymous request (no logged-in HRMS user): allowed ONLY on the
        //   intentional public onboarding path (POST /api/public/onboard).
        //   That path sets its own fixed trial defaults, then calls this.
        // - Logged-in caller: must be a super admin. Ordinary employees and
        //   organisation admins cannot create organisations.
        // This keeps the public onboarding flow working and closes the
        // logged-in create path at the service layer, for every caller.
        UserPrincipal principal = CurrentUserAccess.currentPrincipalOrNull();
        if (principal != null && !CurrentUserAccess.isSuperAdmin(principal)) {
            log.warn("[ORG_CREATE] denied: caller is not a super admin");
            throw new AccessDeniedException("Access denied");
        }
        if (principal != null) {
            log.info("[ORG_CREATE] callerId={} role=SUPER_ADMIN", principal.getId());
        }
        return createOrganisation(dto);
    }

    @Override
    public OrganisationDTO createBySuperAdmin(OrganisationDTO dto) {
        UserPrincipal principal = CurrentUserAccess.currentPrincipalOrNull();
        if (principal == null || !CurrentUserAccess.isSuperAdmin(principal)) {
            log.warn("[ORG_CREATE] denied: super admin required");
            throw new AccessDeniedException("Access denied");
        }
        log.info("[ORG_CREATE] callerId={} role=SUPER_ADMIN", principal.getId());
        return createOrganisation(dto);
    }

    private OrganisationDTO createOrganisation(OrganisationDTO dto) {
        Organisation org = mapper.toOrganisationEntity(dto);
        organisationRepo.save(org);

        // 2) if admin present, create user account + admin entity
        if (dto.getAdminEmail() != null && dto.getAdminPassword() != null && dto.getAdminFullName() != null) {

            // create user account via UserService
            User user = userService.createUser(dto.getAdminEmail(), dto.getAdminPassword(), "ORG_ADMIN", "ORG_ADMIN",
                    org.getId());

            if (user == null) {
                log.info("user is not created,see the issue in userservice impl.");
            }

            // create admin entity
            OrganisationAdmin adminEntity = mapper.toAdminEntity(dto);
            adminEntity.setOrganisation(org);
            adminRepo.save(adminEntity);

            // link back
            org.setOrgAdmin(adminEntity);
            organisationRepo.save(org);

            // 4) create default policy
            organisationPolicyService.createDefaultPolicy(org);
        }

        // 3) assign default modules
        organisationModuleService.assignModuleToOrganisation(org.getId(), DEFAULT_HRMS_MODULES);

        return toDto(org);
    }

    @Override
    public OrganisationDetailDTO getOrganisationDetailsById(Long id) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));

        Long totalEmployees = employeeRepo.countByOrganisationIdAndDeletedFalse(id);
        Long totalDepartments = departmentRepo.countByOrganisation(org);

        log.info("Organisation details retrieved successfully");
        log.info("Organisation ID: {}", id);
        log.info("Total Employees: {}, {}", totalEmployees, totalDepartments);
        log.info("Total Departments: {}", totalDepartments);

        OrganisationDetailDTO detailDTO = OrganisationDetailDTO.builder()
                .id(org.getId())
                .name(org.getName())
                .domain(org.getDomain())
                .timeZone(org.getTimeZone())
                .prefix(org.getEmpPrefix())
                .contactEmail(org.getContactEmail())
                .contactPhone(org.getContactPhone())
                .address(org.getAddress())
                .country(org.getCountry())
                .logoUrl(org.getLogoUrl())
                .maxEmployees(org.getMaxEmployees())
                .isActive(org.getIsActive())
                .validity(org.getValidity())
                .totalEmployees(totalEmployees)
                .totalDepartments(totalDepartments)
                .build();

        return detailDTO;
    }

    @Override
    public OrganisationDTO getOrganisationById(Long id) {
        return organisationRepo.findById(id)
                .map(this::toDto)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
    }

    @Override
    public boolean existsByEmpPrefix(String empPrefix) {
        return organisationRepo.existsByEmpPrefix(empPrefix);
    }

    @Override
    public OrganisationDTO updateOrganisation(Long id, OrganisationDTO dto) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));

        org.setName(dto.getName());
        org.setDomain(dto.getDomain());
        org.setTimeZone(dto.getTimeZone());
        org.setEmpPrefix(dto.getPrefix());
        org.setContactEmail(dto.getContactEmail());
        org.setContactPhone(dto.getContactPhone());
        org.setAddress(dto.getAddress());
        org.setCountry(dto.getCountry());
        org.setLogoUrl(dto.getLogoUrl());
        org.setPan(dto.getPan());
        org.setTan(dto.getTan());
        org.setValidity(dto.getValidity());
        org.setMaxEmployees(dto.getMaxEmployees());

        organisationRepo.save(org);
        return toDto(org);
    }

    @Override
    public OrganisationDTO toggleStatus(Long id, boolean activate) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
        org.setIsActive(activate);
        org.setSuspendedReason(activate ? null : "Revoked by SuperAdmin");
        organisationRepo.save(org);
        return toDto(org);
    }

    @Override
    public OrganisationDTO extendValidity(Long id, LocalDate newValidity) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
        org.setValidity(newValidity);
        organisationRepo.save(org);
        return toDto(org);
    }

    @Override
    public OrganisationDTO increaseMaxEmployees(Long id, Integer newLimit) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
        org.setMaxEmployees(newLimit);
        organisationRepo.save(org);
        return toDto(org);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganisationDTO getById(Long id) {
        Organisation org = organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
        return toDto(org);
    }

    @Override
    @Transactional
    public void updateStatus(Long id, boolean status, String reasone) {
        organisationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Organisation not found"));
        organisationRepo.updateStatus(id, status, reasone);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrganisationDTO> getAll() {
        return organisationRepo.findAllByOrderByIdDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public List<OrganisationDTO> getAllOrganisations() {

        return organisationRepo.findAllByOrderByIdDesc()
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public List<OrganisationDTO> getAllOrganisationsWithAdmins() {
        return organisationRepo.findAllWithAdmins()
                .stream()
                .map(row -> {
                    Organisation org = (Organisation) row[0];
                    OrganisationAdmin admin = (OrganisationAdmin) row[1];
                    return toDto(org, admin);
                })
                .toList();
    }

    @Override
    public void delete(Long id) {
        organisationRepo.deleteById(id);
    }

    private OrganisationDTO toDto(Organisation org, OrganisationAdmin admin) {
        return OrganisationDTO.builder()
                .id(org.getId())
                .name(org.getName())
                .domain(org.getDomain())
                .timeZone(org.getTimeZone())
                .prefix(org.getEmpPrefix())
                .padding(org.getPadding())
                .contactEmail(org.getContactEmail())
                .contactPhone(org.getContactPhone())
                .address(org.getAddress())
                .country(org.getCountry())
                .logoUrl(org.getLogoUrl())
                .pan(org.getPan())
                .tan(org.getTan())
                .gst(org.getGst())
                .aadhar(org.getAadhar() != null ? org.getAadhar() : "")
                .panUrl(org.getPanUrl() != null ? org.getPanUrl() : "")
                .tanUrl(org.getTanUrl() != null ? org.getTanUrl() : "")
                .gstUrl(org.getGstUrl() != null ? org.getGstUrl() : "")
                .aadharUrl(org.getAadharUrl() != null ? org.getAadharUrl() : "")
                .isPanVerified(org.isPanVerified())
                .isTanVerified(org.isTanVerified())
                .isGstVerified(org.isGstVerified())
                .isAadharVerified(org.isAadharVerified())
                .maxEmployees(org.getMaxEmployees())
                .isActive(org.getIsActive())
                .validity(org.getValidity())
                .suspendedReason(org.getSuspendedReason())
                .adminFullName(admin != null ? admin.getFullName() : "NA")
                .adminEmail(admin != null ? admin.getEmail() : "NA")
                .build();
    }

    private OrganisationDTO toDto(Organisation org) {
        OrganisationAdmin admin = adminRepo.findByOrganisation_Id(org.getId());

        return OrganisationDTO.builder()
                .id(org.getId())
                .name(org.getName())
                .domain(org.getDomain())
                .timeZone(org.getTimeZone())
                .prefix(org.getEmpPrefix())
                .padding(org.getPadding())
                .contactEmail(org.getContactEmail())
                .contactPhone(org.getContactPhone())
                .address(org.getAddress())
                .country(org.getCountry())
                .logoUrl(org.getLogoUrl())
                .pan(org.getPan())
                .tan(org.getTan())
                .maxEmployees(org.getMaxEmployees())
                .isActive(org.getIsActive())
                .validity(org.getValidity())
                .suspendedReason(org.getSuspendedReason())
                .adminFullName(admin != null ? admin.getFullName() : "NA")
                .adminEmail(admin != null ? admin.getEmail() : "NA")
                .build();
    }
}
