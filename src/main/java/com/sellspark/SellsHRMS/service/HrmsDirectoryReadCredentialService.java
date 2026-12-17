package com.sellspark.SellsHRMS.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;
import com.sellspark.SellsHRMS.repository.HrmsDirectoryReadCredentialRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrmsDirectoryReadCredentialService {

    public static final String DEFAULT_SCOPE = HrmsDirectoryReadCredential.SCOPE_DIRECTORY_READ;

    private final HrmsDirectoryReadCredentialRepository repository;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int KEY_BYTES = 32;
    private static final int PREFIX_LENGTH = 12;

    public record GeneratedCredential(Long id, String rawKey, String keyPrefix, String scope) {}

    @Transactional
    public GeneratedCredential generate(Long organisationId, String scope, Long createdByUserId, String label) {
        if (organisationId == null) {
            throw new IllegalArgumentException("organisationId is required");
        }
        String effectiveScope = (scope == null || scope.isBlank()) ? DEFAULT_SCOPE : scope.trim();

        String rawKey = generateRawKey();
        String hash = sha256Hex(rawKey);
        String prefix = rawKey.substring(0, Math.min(PREFIX_LENGTH, rawKey.length()));

        HrmsDirectoryReadCredential credential = HrmsDirectoryReadCredential.builder()
                .organisationId(organisationId)
                .keyHash(hash)
                .keyPrefix(prefix)
                .scope(effectiveScope)
                .label(label)
                .createdByUserId(createdByUserId)
                .isActive(Boolean.TRUE)
                .build();
        repository.save(credential);

        // Never log the raw credential or its hash in full.
        log.info("Generated HRMS directory-read credential id={} organisation={} scope={} prefix={}",
                credential.getId(), organisationId, effectiveScope, prefix);
        return new GeneratedCredential(credential.getId(), rawKey, prefix, effectiveScope);
    }

    @Transactional
    public GeneratedCredential rotate(Long organisationId, String scope, Long createdByUserId, String label) {
        String effectiveScope = (scope == null || scope.isBlank()) ? DEFAULT_SCOPE : scope.trim();

        // Create the replacement first, then revoke prior active credentials so a failure
        // during generation cannot leave the organisation without a usable credential.
        GeneratedCredential generated = generate(organisationId, effectiveScope, createdByUserId, label);

        List<HrmsDirectoryReadCredential> previous = repository
                .findByOrganisationIdAndScopeAndIsActiveTrue(organisationId, effectiveScope);
        for (HrmsDirectoryReadCredential existing : previous) {
            if (existing.getId() != null && existing.getId().equals(generated.id())) {
                continue;
            }
            existing.setIsActive(Boolean.FALSE);
            existing.setRevokedAt(LocalDateTime.now());
            existing.setRevokedReason("rotated");
            repository.save(existing);
        }
        return generated;
    }

    @Transactional
    public void revoke(Long credentialId, Long organisationId, String reason) {
        HrmsDirectoryReadCredential credential = organisationId == null
                ? repository.findById(credentialId).orElse(null)
                : repository.findByIdAndOrganisationId(credentialId, organisationId).orElse(null);
        if (credential == null) {
            return;
        }
        credential.setIsActive(Boolean.FALSE);
        credential.setRevokedAt(LocalDateTime.now());
        credential.setRevokedReason(reason == null || reason.isBlank() ? "revoked" : reason);
        repository.save(credential);
    }

    @Transactional
    public void revokeAll(Long organisationId, String scope) {
        String effectiveScope = (scope == null || scope.isBlank()) ? null : scope.trim();
        List<HrmsDirectoryReadCredential> credentials = organisationId == null
                ? repository.findAll()
                : repository.findByOrganisationIdAndIsActiveTrue(organisationId);
        for (HrmsDirectoryReadCredential credential : credentials) {
            if (effectiveScope != null && !effectiveScope.equals(credential.getScope())) {
                continue;
            }
            credential.setIsActive(Boolean.FALSE);
            credential.setRevokedAt(LocalDateTime.now());
            credential.setRevokedReason("revoked");
            repository.save(credential);
        }
    }

    @Transactional(readOnly = true)
    public Optional<HrmsDirectoryReadCredential> validate(String rawKey, String expectedScope) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        String candidate = rawKey.trim();
        String candidateHash = sha256Hex(candidate);
        String prefix = candidate.substring(0, Math.min(PREFIX_LENGTH, candidate.length()));

        List<HrmsDirectoryReadCredential> candidates = repository.findByKeyPrefixAndIsActiveTrue(prefix);
        if (candidates == null || candidates.isEmpty()) {
            // Fallback hash lookup keeps validation working if a caller only exposes the
            // indexed hash lookup; the comparison below remains constant-time.
            candidates = repository.findByKeyHashAndIsActiveTrue(candidateHash)
                    .map(List::of)
                    .orElseGet(List::of);
        }
        for (HrmsDirectoryReadCredential stored : candidates) {
            if (stored.getIsActive() == null || !stored.getIsActive()) {
                continue;
            }
            if (expectedScope != null && !expectedScope.equals(stored.getScope())) {
                continue;
            }
            if (stored.getKeyHash() == null || stored.getKeyHash().length() != candidateHash.length()) {
                continue;
            }
            // Constant-time comparison of the full hash.
            if (MessageDigest.isEqual(
                    candidateHash.getBytes(StandardCharsets.UTF_8),
                    stored.getKeyHash().getBytes(StandardCharsets.UTF_8))) {
                return Optional.of(stored);
            }
        }

        // Avoid leaking timing information when no prefix match exists by performing
        // a dummy comparison against the candidate hash.
        MessageDigest.isEqual(candidateHash.getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8));
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public List<HrmsDirectoryReadCredential> list(Long organisationId) {
        if (organisationId == null) {
            return repository.findAll();
        }
        return repository.findByOrganisationId(organisationId);
    }

    public static String sha256Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String generateRawKey() {
        byte[] bytes = new byte[KEY_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}