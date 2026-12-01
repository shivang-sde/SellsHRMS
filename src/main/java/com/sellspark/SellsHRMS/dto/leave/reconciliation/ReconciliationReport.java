package com.sellspark.SellsHRMS.dto.leave.reconciliation;

import java.time.LocalDateTime;
import java.util.List;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconciliationReport {

    private Long organisationId;

    private String leaveYear;

    private boolean healthy;

    private List<InvariantViolation> violations;

    private LocalDateTime checkedAt;
}
