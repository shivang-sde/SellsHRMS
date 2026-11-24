package com.sellspark.SellsHRMS.service;

import com.sellspark.SellsHRMS.dto.dashboard.EmployeeDashboardResponse;

public interface EmployeeDashboardService {

    EmployeeDashboardResponse getDashboard(Long organisationId, Long employeeId);
}
