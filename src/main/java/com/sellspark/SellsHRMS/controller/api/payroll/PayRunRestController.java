package com.sellspark.SellsHRMS.controller.api.payroll;

import com.sellspark.SellsHRMS.dto.payroll.PayRunDTO;
import com.sellspark.SellsHRMS.dto.payroll.PayRunDetailDTO;
import com.sellspark.SellsHRMS.dto.payroll.PayRunRequestDTO;
import com.sellspark.SellsHRMS.dto.payroll.SalarySlipDTO;
import com.sellspark.SellsHRMS.entity.payroll.PayRun;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.service.payroll.PayRunService;
import com.sellspark.SellsHRMS.service.payroll.PayrollCalculationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/payroll/payruns")
@RequiredArgsConstructor
public class PayRunRestController {

    private final PayRunService payRunService;
    private final PayrollCalculationService payrollCalculationService;

    @PostMapping
    public ResponseEntity<PayRunDTO> create(@RequestBody PayRunRequestDTO request) {

    return ResponseEntity.ok(
        payRunService.createPayRun(request)
    );
}


  
    @GetMapping("/{id}/slips")
    public ResponseEntity<PayRunDetailDTO> getPayRunDetails(@PathVariable Long id) {
        return ResponseEntity.ok(payRunService.getPayRunDetails(id));
    }

  
    @PostMapping("/{payRunId}/process")
    public ResponseEntity<List<SalarySlipDTO>> process(@PathVariable Long payRunId,
            @AuthenticationPrincipal UserPrincipal principal) {
        PayRunDTO payRun = payRunService.getPayRun(payRunId);

        // Validate: only READY status may enter the calculation workflow
        if (payRun.getStatus() != PayRun.PayRunStatus.READY) {
            String msg = "PayRun status [" + payRun.getStatus().name() + "] is not eligible for processing. Only READY status may be processed.";
            log.warn(msg);
            throw new IllegalStateException(msg);
        }

        // Enforce tenant isolation: only the owning organisation may process
        if (principal != null && !"SUPER_ADMIN".equals(principal.getSystemRole())) {
            Long principalOrgId = principal.getOrganisationId();
            if (principalOrgId != null && !principalOrgId.equals(payRun.getOrganisationId())) {
                String msg = "PayRun organisation [" + payRun.getOrganisationId() + "] does not match authenticated organisation [" + principalOrgId + "]";
                log.warn(msg);
                throw new AccessDeniedException(msg);
            }
        }

        PayRun entity = new PayRun();
        entity.setId(payRunId);
        entity.setStartDate(payRun.getStartDate());
        entity.setEndDate(payRun.getEndDate());
        List<SalarySlipDTO> slips = payrollCalculationService.runPayroll(payRun.getOrganisationId(), entity);
        return ResponseEntity.ok(slips);
    }

    // ✅ Get PayRuns by Organisation
    @GetMapping("/organisation/{orgId}")
    public ResponseEntity<List<PayRunDTO>> getByOrg(@PathVariable Long orgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (principal != null && !"SUPER_ADMIN".equals(principal.getSystemRole())) {
            Long principalOrgId = principal.getOrganisationId();
            if (principalOrgId != null && !principalOrgId.equals(orgId)) {
                String msg = "Organisation [" + orgId + "] does not match authenticated organisation [" + principalOrgId + "]";
                log.warn(msg);
                throw new AccessDeniedException(msg);
            }
        }
        return ResponseEntity.ok(payRunService.getPayRuns(orgId));
    }
}
