package com.sellspark.SellsHRMS.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.sellspark.SellsHRMS.entity.AttendanceAudit;

@Repository
public interface AttendanceAuditRepository extends JpaRepository<AttendanceAudit, Long> {
    List<AttendanceAudit> findBySummaryIdOrderByEditedAtDesc(Long summaryId);
}
