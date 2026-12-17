package com.sellspark.SellsHRMS.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sellspark.SellsHRMS.entity.HrmsDirectoryReadCredential;
import com.sellspark.SellsHRMS.repository.HrmsDirectoryReadCredentialRepository;

class HrmsDirectoryReadCredentialServiceTest {

    private HrmsDirectoryReadCredentialRepository repository;
    private HrmsDirectoryReadCredentialService service;

    @BeforeEach
    void setUp() {
        repository = mock(HrmsDirectoryReadCredentialRepository.class);
        service = new HrmsDirectoryReadCredentialService(repository);
    }

    @Test
    void generatedCredentialIsNotStoredRawAndValidates() {
        when(repository.save(any())).thenAnswer(invocation -> {
            HrmsDirectoryReadCredential c = invocation.getArgument(0);
            c.setId(42L);
            return c;
        });

        var generated = service.generate(10L, null, 7L, "test");
        assertThat(generated.rawKey()).hasSize(64);
        assertThat(generated.keyPrefix()).hasSize(12);

        HrmsDirectoryReadCredential stored = new HrmsDirectoryReadCredential();
        stored.setId(42L);
        stored.setOrganisationId(10L);
        stored.setKeyHash(HrmsDirectoryReadCredentialService.sha256Hex(generated.rawKey()));
        stored.setKeyPrefix(generated.keyPrefix());
        stored.setScope("directory:read");
        stored.setIsActive(true);

        when(repository.findByKeyPrefixAndIsActiveTrue(generated.keyPrefix()))
                .thenReturn(List.of(stored));

        assertThat(service.validate(generated.rawKey(), "directory:read")).isPresent();
        assertThat(service.validate("wrong", "directory:read")).isEmpty();
    }

    @Test
    void missingOrBlankCredentialIsRejected() {
        assertThat(service.validate(null, "directory:read")).isEmpty();
        assertThat(service.validate("   ", "directory:read")).isEmpty();
    }

    @Test
    void revokedCredentialIsRejected() {
        String raw = "a".repeat(64);
        HrmsDirectoryReadCredential stored = new HrmsDirectoryReadCredential();
        stored.setKeyHash(HrmsDirectoryReadCredentialService.sha256Hex(raw));
        stored.setKeyPrefix(raw.substring(0, 12));
        stored.setScope("directory:read");
        stored.setIsActive(false);

        when(repository.findByKeyPrefixAndIsActiveTrue(raw.substring(0, 12)))
                .thenReturn(List.of(stored));

        assertThat(service.validate(raw, "directory:read")).isEmpty();
    }

    @Test
    void incorrectScopeIsRejected() {
        String raw = "b".repeat(64);
        HrmsDirectoryReadCredential stored = new HrmsDirectoryReadCredential();
        stored.setKeyHash(HrmsDirectoryReadCredentialService.sha256Hex(raw));
        stored.setKeyPrefix(raw.substring(0, 12));
        stored.setScope("other:scope");
        stored.setIsActive(true);

        when(repository.findByKeyPrefixAndIsActiveTrue(raw.substring(0, 12)))
                .thenReturn(List.of(stored));

        assertThat(service.validate(raw, "directory:read")).isEmpty();
    }

    @Test
    void rotationRevokesPreviousCredential() {
        when(repository.save(any())).thenAnswer(invocation -> {
            HrmsDirectoryReadCredential c = invocation.getArgument(0);
            if (c.getId() == null) {
                c.setId(99L);
            }
            return c;
        });

        // Existing active credential for the organisation/scope.
        HrmsDirectoryReadCredential oldCredential = new HrmsDirectoryReadCredential();
        oldCredential.setId(1L);
        oldCredential.setOrganisationId(10L);
        oldCredential.setScope("directory:read");
        oldCredential.setIsActive(true);
        when(repository.findByOrganisationIdAndScopeAndIsActiveTrue(10L, "directory:read"))
                .thenReturn(List.of(oldCredential));

        var rotated = service.rotate(10L, "directory:read", 7L, "rotated");
        assertThat(rotated.rawKey()).isNotBlank();
        assertThat(oldCredential.getIsActive()).isFalse();
        assertThat(oldCredential.getRevokedReason()).isEqualTo("rotated");
    }
}