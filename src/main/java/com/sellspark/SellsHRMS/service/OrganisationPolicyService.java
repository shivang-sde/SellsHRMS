package com.sellspark.SellsHRMS.service;

import java.util.Optional;

import com.sellspark.SellsHRMS.dto.organisation.OrganisationPolicyDTO;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.OrganisationPolicy;
import com.sellspark.SellsHRMS.config.UserPrincipal;

public interface OrganisationPolicyService {

    OrganisationPolicy createOrUpdatePolicy(Long orgId, OrganisationPolicyDTO policyDTO);

    void createDefaultPolicy(Organisation org);

    Optional<OrganisationPolicy> getPolicyForOrg(Long orgId);

    OrganisationPolicyDTO getOrganisationPolicyByOrgId(Long orgId);

    OrganisationPolicyDTO getOtpLoginPolicy(UserPrincipal principal);

    OrganisationPolicyDTO updateOtpLoginEnabled(UserPrincipal principal, Boolean otpLoginEnabled);

    void validateOtpLoginSmtpConfiguration(UserPrincipal principal);

    // Integer getMaxLeavesPerYear(Long orgId);

    boolean isLeaveEncashmentEnabled(Long orgId);

    // boolean isHolidayCountedInLeave(Long orgId);

    int getAutoPunchOutAfterHours(Long orgId);
}
