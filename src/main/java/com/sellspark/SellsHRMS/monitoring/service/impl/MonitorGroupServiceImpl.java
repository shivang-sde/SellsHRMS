package com.sellspark.SellsHRMS.monitoring.service.impl;

import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.monitoring.dto.*;
import com.sellspark.SellsHRMS.monitoring.entity.*;
import com.sellspark.SellsHRMS.monitoring.repository.*;
import com.sellspark.SellsHRMS.monitoring.service.MonitorGroupService;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.sellspark.SellsHRMS.exception.core.HRMSException;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MonitorGroupServiceImpl implements MonitorGroupService {

    private final MonitorGroupRepository groupRepository;
    private final MonitorGroupUrlRepository groupUrlRepository;
    private final MonitorGroupMemberRepository groupMemberRepository;
    private final MonitorUrlRepository urlRepository;
    private final OrganisationRepository organisationRepository;
    private final UserRepository userRepository;

    // ==================== Group CRUD ====================

    @Override
    public GroupDTO createGroup(CreateGroupRequest request, Long organisationId, Long createdBy) {
        Organisation organisation = organisationRepository.findById(organisationId)
                .orElseThrow(() -> new HRMSException(
                        "Organisation not found with id: " + organisationId,
                        "ORGANISATION_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        User creator = userRepository.findById(createdBy)
                .orElseThrow(() -> new HRMSException(
                        "User not found with id: " + createdBy,
                        "USER_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        MonitorGroup group = MonitorGroup.builder()
                .id(UUID.randomUUID().toString())
                .organisation(organisation)
                .name(request.getName())
                .description(request.getDescription())
                .createdBy(creator)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        MonitorGroup saved = groupRepository.save(group);
        log.info("Group created: {} by {}", saved.getName(), creator.getEmail());
        return convertToGroupDTO(saved);
    }

    @Override
    public GroupDTO updateGroup(String id, UpdateGroupRequest request, Long organisationId, Long userId) {
        MonitorGroup group = getGroupEntity(id, organisationId);

        if (request.getName() != null) {
            group.setName(request.getName());
        }
        if (request.getDescription() != null) {
            group.setDescription(request.getDescription());
        }

        group.setUpdatedAt(LocalDateTime.now());

        MonitorGroup updated = groupRepository.save(group);
        log.info("Group updated: {} by user {}", updated.getName(), userId);
        return convertToGroupDTO(updated);
    }

    @Override
    public void deleteGroup(String id, Long organisationId, Long userId) {
        MonitorGroup group = getGroupEntity(id, organisationId);
        groupRepository.delete(group);
        log.info("Group deleted: {} by user {}", group.getName(), userId);
    }

    // ==================== Group Queries ====================

    @Override
    public List<GroupListDTO> getGroups(Long organisationId, Long userId) {
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new HRMSException(
                        "User not found with id: " + userId,
                        "USER_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        List<MonitorGroup> groups;
        if (currentUser.getSystemRole() == User.SystemRole.SUPER_ADMIN) {
            groups = groupRepository.findAll();
        } else {
            groups = groupRepository.findByOrganisationId(organisationId);
        }

        return groups.stream()
                .map(this::convertToGroupListDTO)
                .collect(Collectors.toList());
    }

    @Override
    public GroupDetailDTO getGroupDetail(String id, Long organisationId, Long userId) {
        MonitorGroup group = getGroupEntity(id, organisationId);
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new HRMSException(
                        "User not found with id: " + userId,
                        "USER_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        // Validate access for non-super-admin
        if (currentUser.getSystemRole() != User.SystemRole.SUPER_ADMIN) {
            if (!group.getOrganisation().getId().equals(organisationId)) {
                throw new HRMSException(
                        "Access denied: Group belongs to a different organisation.",
                        "GROUP_ACCESS_DENIED",
                        HttpStatus.FORBIDDEN);
            }
        }

        // Get URLs in this group
        List<MonitorUrl> urls = groupUrlRepository.findUrlsByGroupId(id);

        log.info("Fetching URLs for Group ID: {}", id);
        // Get members in this group with user details
        List<MonitorGroupMember> members = groupMemberRepository.findByGroupIdWithUser(id);
        log.info("Found {} URLs", urls.size());
        // Get available users (all users in organisation except current members)
        List<UserBasicDTO> availableUsers = getAvailableUsers(group, organisationId, currentUser);

        return GroupDetailDTO.builder()
                .group(convertToGroupDTO(group))
                .urls(urls.stream()
                        .map(this::convertToUrlListItemDTO)
                        .collect(Collectors.toList()))
                .members(members.stream()
                        .map(this::convertToGroupMemberDTO)
                        .collect(Collectors.toList()))
                .availableUsers(availableUsers)
                .build();
    }

    @Override
    public List<UrlListItemDTO> getAvailableUrlsForGroup(String groupId, Long organisationId, Long userId,
            String search) {
        // Verify the group exists and belongs to the org before listing
        getGroupEntity(groupId, organisationId);

        // 1. Get IDs of URLs already in this group
        List<String> existingUrlIds = groupUrlRepository.findUrlIdsByGroupId(groupId);

        // 2. Fetch all URLs for the organisation (excluding those in the group)
        List<MonitorUrl> allUrls;

        if (search != null && !search.isEmpty()) {
            allUrls = urlRepository.findByOrganisationIdAndNameContainingIgnoreCaseAndIdNotIn(
                    organisationId, search, existingUrlIds);
        } else {
            allUrls = urlRepository.findByOrganisationIdAndIdNotIn(
                    organisationId, existingUrlIds);
        }

        return allUrls.stream()
                .map(this::convertToUrlListItemDTO)
                .collect(Collectors.toList());
    }

    // ==================== Group URL Management ====================

    @Override
    public void addUrlToGroup(String groupId, String urlId, Long organisationId, Long userId) {
        MonitorGroup group = getGroupEntity(groupId, organisationId);
        MonitorUrl url = urlRepository.findById(urlId)
                .orElseThrow(() -> new HRMSException(
                        "URL not found with id: " + urlId,
                        "URL_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        // Validate URL belongs to same organisation
        if (!url.getOrganisation().getId().equals(organisationId)) {
            throw new HRMSException(
                    "Access denied: URL belongs to a different organisation.",
                    "URL_ACCESS_DENIED",
                    HttpStatus.FORBIDDEN);
        }

        // Check if already exists
        if (groupUrlRepository.existsByGroupIdAndUrlId(groupId, urlId)) {
            throw new HRMSException(
                    "This URL is already part of the group.",
                    "URL_ALREADY_IN_GROUP",
                    HttpStatus.CONFLICT);
        }

        MonitorGroupUrl groupUrl = MonitorGroupUrl.builder()
                .id(UUID.randomUUID().toString())
                .group(group)
                .url(url)
                .createdAt(LocalDateTime.now())
                .build();

        groupUrlRepository.save(groupUrl);
        log.info("URL {} added to group {} by user {}", url.getName(), group.getName(), userId);
    }

    @Override
    public void removeUrlFromGroup(String groupId, String urlId, Long organisationId, Long userId) {
        // Verify group exists and belongs to organisation
        getGroupEntity(groupId, organisationId);

        if (!groupUrlRepository.existsByGroupIdAndUrlId(groupId, urlId)) {
            throw new HRMSException(
                    "This URL is not part of the group.",
                    "URL_NOT_IN_GROUP",
                    HttpStatus.NOT_FOUND);
        }

        groupUrlRepository.deleteByGroupIdAndUrlId(groupId, urlId);
        log.info("URL {} removed from group {} by user {}", urlId, groupId, userId);
    }

    // ==================== Group Member Management ====================

    @Override
    public void addMemberToGroup(String groupId, Long memberId, Long organisationId, Long addedBy) {
        MonitorGroup group = getGroupEntity(groupId, organisationId);

        User user = userRepository.findById(memberId)
                .orElseThrow(() -> new HRMSException(
                        "User not found with id: " + memberId,
                        "USER_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        User adder = userRepository.findById(addedBy)
                .orElseThrow(() -> new HRMSException(
                        "Admin user not found with id: " + addedBy,
                        "ADMIN_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        // Check if user belongs to same organisation (for non-super-admin)
        if (adder.getSystemRole() != User.SystemRole.SUPER_ADMIN) {
            if (user.getOrganisation() == null
                    || !user.getOrganisation().getId().equals(organisationId)) {
                throw new HRMSException(
                        "The selected user does not belong to your organisation.",
                        "USER_ORG_MISMATCH",
                        HttpStatus.FORBIDDEN);
            }
        }

        // Check if already member
        if (groupMemberRepository.existsByGroupIdAndUserId(groupId, memberId)) {
            throw new HRMSException(
                    "This user is already a member of the group.",
                    "USER_ALREADY_IN_GROUP",
                    HttpStatus.CONFLICT);
        }

        MonitorGroupMember member = MonitorGroupMember.builder()
                .id(UUID.randomUUID().toString())
                .group(group)
                .user(user)
                .addedBy(adder)
                .createdAt(LocalDateTime.now())
                .build();

        groupMemberRepository.save(member);
        log.info("User {} added to group {} by {}", user.getEmail(), group.getName(), adder.getEmail());
    }

    @Override
    public void removeMemberFromGroup(String groupId, Long memberId, Long organisationId, Long userId) {
        // Verify group exists and belongs to organisation
        getGroupEntity(groupId, organisationId);

        if (!groupMemberRepository.existsByGroupIdAndUserId(groupId, memberId)) {
            throw new HRMSException(
                    "This user is not a member of the group.",
                    "USER_NOT_IN_GROUP",
                    HttpStatus.NOT_FOUND);
        }

        groupMemberRepository.deleteByGroupIdAndUserId(groupId, memberId);
        log.info("User {} removed from group {} by user {}", memberId, groupId, userId);
    }

    // ==================== Private Helper Methods ====================

    /**
     * Fetch a group by ID, ensuring it exists and belongs to the given organisation.
     * Throws:
     *  - 404 GROUP_NOT_FOUND if the group doesn't exist
     *  - 403 GROUP_ACCESS_DENIED if the group belongs to a different org
     */
    private MonitorGroup getGroupEntity(String id, Long organisationId) {
        MonitorGroup group = groupRepository.findById(id)
                .orElseThrow(() -> new HRMSException(
                        "Group not found with id: " + id,
                        "GROUP_NOT_FOUND",
                        HttpStatus.NOT_FOUND));

        if (group.getOrganisation() == null
                || !group.getOrganisation().getId().equals(organisationId)) {
            throw new HRMSException(
                    "Access denied: Group belongs to a different organisation.",
                    "GROUP_ACCESS_DENIED",
                    HttpStatus.FORBIDDEN);
        }
        return group;
    }

    private List<UserBasicDTO> getAvailableUsers(MonitorGroup group, Long organisationId, User currentUser) {
        List<Long> existingMemberIds = groupMemberRepository.findUserIdsByGroupId(group.getId());

        List<User> allUsers;
        if (currentUser.getSystemRole() == User.SystemRole.SUPER_ADMIN) {
            allUsers = userRepository.findAll();
        } else {
            allUsers = userRepository.findByOrganisationId(organisationId);
        }

        return allUsers.stream()
                .filter(u -> !existingMemberIds.contains(u.getId()))
                .map(this::convertToUserBasicDTO)
                .collect(Collectors.toList());
    }

    // ==================== Converter Methods ====================

    private GroupDTO convertToGroupDTO(MonitorGroup group) {
        return GroupDTO.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .createdAt(group.getCreatedAt())
                .createdByName(group.getCreatedBy() != null ? group.getCreatedBy().getEmail() : null)
                .build();
    }

    private GroupListDTO convertToGroupListDTO(MonitorGroup group) {
        log.info("count url : " + groupUrlRepository.countByGroupId(group.getId()));
        log.info("count member : " + groupMemberRepository.countByGroupId(group.getId()));

        return GroupListDTO.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .urlCount(groupUrlRepository.countByGroupId(group.getId()))
                .memberCount(groupMemberRepository.countByGroupId(group.getId()))
                .createdAt(group.getCreatedAt())
                .build();
    }

    private UrlListItemDTO convertToUrlListItemDTO(MonitorUrl url) {
        return UrlListItemDTO.builder()
                .id(url.getId())
                .name(url.getName())
                .url(url.getUrl())
                .currentStatus(url.getCurrentStatus().name())
                .uptimePercentage(url.getUptimePercentage().doubleValue())
                .lastResponseTime(url.getLastResponseTime())
                .lastCheckedAt(url.getLastCheckedAt())
                .isActive(url.getIsActive())
                .checkInterval(url.getCheckInterval())
                .build();
    }

    private GroupMemberDTO convertToGroupMemberDTO(MonitorGroupMember member) {
        User user = member.getUser();
        User addedBy = member.getAddedBy();

        return GroupMemberDTO.builder()
                .userId(user.getId())
                .firstName(user.getEmployee() != null ? user.getEmployee().getFirstName() : "")
                .lastName(user.getEmployee() != null ? user.getEmployee().getLastName() : "")
                .email(user.getEmail())
                .role(user.getSystemRole() != null ? user.getSystemRole().name() : "")
                .addedAt(member.getCreatedAt())
                .addedByName(addedBy != null ? addedBy.getEmail() : null)
                .build();
    }

    private UserBasicDTO convertToUserBasicDTO(User user) {
        return UserBasicDTO.builder()
                .id(user.getId())
                .firstName(user.getEmployee() != null ? user.getEmployee().getFirstName() : "")
                .lastName(user.getEmployee() != null ? user.getEmployee().getLastName() : "")
                .email(user.getEmail())
                .employeeCode(user.getEmployee() != null ? user.getEmployee().getEmployeeCode() : null)
                .build();
    }
}