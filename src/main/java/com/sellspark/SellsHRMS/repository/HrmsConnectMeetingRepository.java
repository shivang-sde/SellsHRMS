package com.sellspark.SellsHRMS.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.HrmsConnectMeeting;

public interface HrmsConnectMeetingRepository extends JpaRepository<HrmsConnectMeeting, Long> {

    Optional<HrmsConnectMeeting> findByExternalRef(String externalRef);

    List<HrmsConnectMeeting> findByOrganisationIdAndCreatedByUserIdOrderByCreatedAtDesc(
            Long organisationId, Long createdByUserId);

    List<HrmsConnectMeeting> findByOrganisationIdAndSyncStatusInOrderByCreatedAtDesc(
            Long organisationId, List<String> syncStatuses);
}
