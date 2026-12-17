package com.sellspark.SellsHRMS.service;

import java.time.LocalDate;
import java.util.List;

import com.sellspark.SellsHRMS.dto.organisation.*;

public interface OrganisationService {
    OrganisationDTO create(OrganisationDTO dto);

    /**
     * Phase 5.7-B3: super-admin organisation provisioning. Same work as
     * {@link #create(OrganisationDTO)}, but the caller must be a logged-in
     * super admin. Used by the super-admin organisation flow so any present
     * or future caller is checked at the service layer.
     */
    OrganisationDTO createBySuperAdmin(OrganisationDTO dto);

    OrganisationDTO getById(Long id);

    List<OrganisationDTO> getAll();

    OrganisationDetailDTO getOrganisationDetailsById(Long id);

    boolean existsByEmpPrefix(String empPrefix);

    // new
    OrganisationDTO getOrganisationById(Long id);

    List<OrganisationDTO> getAllOrganisations();

    List<OrganisationDTO> getAllOrganisationsWithAdmins();

    OrganisationDTO extendValidity(Long id, LocalDate newValidity);

    OrganisationDTO increaseMaxEmployees(Long id, Integer newLimit);

    OrganisationDTO updateOrganisation(Long id, OrganisationDTO dto);

    OrganisationDTO toggleStatus(Long id, boolean activate);

    void updateStatus(Long id, boolean status, String reason);

    void delete(Long id);
}
