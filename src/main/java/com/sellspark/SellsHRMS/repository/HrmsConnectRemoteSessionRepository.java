package com.sellspark.SellsHRMS.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sellspark.SellsHRMS.entity.HrmsConnectRemoteSession;

public interface HrmsConnectRemoteSessionRepository extends JpaRepository<HrmsConnectRemoteSession, Long> {

    Optional<HrmsConnectRemoteSession> findByExternalRef(String externalRef);
}
