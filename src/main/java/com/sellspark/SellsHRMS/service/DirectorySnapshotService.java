package com.sellspark.SellsHRMS.service;

import java.time.Instant;
import java.util.Base64;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.dto.connect.DirectoryPersonRecord;
import com.sellspark.SellsHRMS.dto.connect.DirectorySnapshotResponse;
import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DirectorySnapshotService {

    private static final int DEFAULT_BATCH = 100;
    private static final int MAX_BATCH = 200;

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public DirectorySnapshotResponse snapshot(Long organisationId, String cursor, Integer requestedBatchSize) {
        if (organisationId == null) {
            throw new IllegalArgumentException("organisationId is required");
        }
        int batchSize = requestedBatchSize == null ? DEFAULT_BATCH : requestedBatchSize;
        if (batchSize <= 0 || batchSize > MAX_BATCH) {
            throw new IllegalArgumentException("batchSize must be between 1 and " + MAX_BATCH);
        }

        Long lastId = parseCursor(cursor);

        // Fetch one extra to detect hasMore.
        List<User> users = userRepository.findByOrganisationIdAndIdGreaterThanOrderByIdAsc(
                organisationId, lastId == null ? 0L : lastId, PageRequest.of(0, batchSize + 1));

        boolean hasMore = users.size() > batchSize;
        if (hasMore) {
            users = users.subList(0, batchSize);
        }

        List<DirectoryPersonRecord> records = users.stream()
                .map(u -> toRecord(organisationId, u))
                .toList();

        String nextCursor = null;
        if (hasMore && !users.isEmpty()) {
            nextCursor = encodeCursor(users.get(users.size() - 1).getId());
        } else if (!hasMore && !users.isEmpty() && users.size() == batchSize) {
            // If we got exactly batchSize, there may still be more; cursor advances to last seen.
            // hasMore is false only because we didn't fetch extra; re-check by size heuristic:
            // We already know hasMore=false from fetch size, so no next cursor needed when exhausted.
        }
        // Always provide next cursor when records present and hasMore.
        if (!hasMore) {
            nextCursor = null;
        } else if (users.isEmpty()) {
            nextCursor = null;
        }

        return new DirectorySnapshotResponse(
                "HRMS",
                String.valueOf(organisationId),
                Instant.now(),
                nextCursor,
                hasMore,
                batchSize,
                records);
    }

    private DirectoryPersonRecord toRecord(Long organisationId, User user) {
        Employee emp = user.getEmployee();
        String employeeId = emp == null ? null : String.valueOf(emp.getId());
        String employeeCode = emp == null ? null : emp.getEmployeeCode();
        String firstName = emp != null ? emp.getFirstName() : null;
        if (firstName == null) firstName = "";
        String lastName = emp != null ? emp.getLastName() : null;
        if (lastName == null) lastName = "";
        String displayName = (firstName + " " + lastName).trim();
        if (displayName.isBlank()) displayName = user.getEmail();

        String department = emp != null && emp.getDepartment() != null ? emp.getDepartment().getName() : null;
        String designation = emp != null && emp.getDesignation() != null ? emp.getDesignation().getTitle() : null;

        String managerSourceUserId = null;
        if (emp != null && emp.getReportingTo() != null) {
            User managerUser = userRepository.findByEmployeeId(emp.getReportingTo().getId()).orElse(null);
            if (managerUser != null) managerSourceUserId = String.valueOf(managerUser.getId());
        }

        String status = mapStatus(user, emp);

        String photoRef = "hrms-photo:" + user.getId() + ":" + organisationId;

        long revision = user.getId() == null ? 0L : user.getId();

        return new DirectoryPersonRecord(
                "HRMS",
                String.valueOf(organisationId),
                String.valueOf(user.getId()),
                employeeId,
                employeeCode,
                firstName,
                lastName,
                displayName,
                user.getEmail(),
                status,
                department,
                designation,
                managerSourceUserId,
                photoRef,
                false,
                null,
                revision,
                user.getSystemRole() == null ? null : user.getSystemRole().name());
    }

    private String mapStatus(User user, Employee emp) {
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            return "INACTIVE";
        }
        if (emp == null) {
            return "ACTIVE";
        }
        if (emp.isDeleted()) {
            return "INACTIVE";
        }
        Employee.EmployeeStatus s = emp.getStatus();
        if (s == null) return "ACTIVE";
        return switch (s) {
            case ACTIVE -> "ACTIVE";
            case INACTIVE -> "INACTIVE";
            case SUSPENDED -> "INACTIVE";
            case TERMINATED -> "TERMINATED";
            case EXIT -> "EXIT";
        };
    }

    private Long parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try {
            String decoded = new String(Base64.getDecoder().decode(cursor), java.nio.charset.StandardCharsets.UTF_8);
            return Long.parseLong(decoded.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("invalid cursor");
        }
    }

    private String encodeCursor(Long id) {
        return Base64.getEncoder().encodeToString(String.valueOf(id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
