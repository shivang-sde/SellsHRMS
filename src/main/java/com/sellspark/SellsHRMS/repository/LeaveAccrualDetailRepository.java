package com.sellspark.SellsHRMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.LeaveAccrualDetail;

public interface LeaveAccrualDetailRepository extends JpaRepository<LeaveAccrualDetail, Long> {

    List<LeaveAccrualDetail> findByAccrualRunIdOrderByIdAsc(Long accrualRunId);

    List<LeaveAccrualDetail> findByEmployeeLeaveBalanceIdOrderByCalculatedAtDescIdDesc(Long balanceId);
}
