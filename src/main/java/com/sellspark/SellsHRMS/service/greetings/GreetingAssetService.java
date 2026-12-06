package com.sellspark.SellsHRMS.service.greetings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingAssetResponse;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset.GreetingAssetType;
import com.sellspark.SellsHRMS.exception.greetings.GreetingNotFoundException;
import com.sellspark.SellsHRMS.repository.greetings.GreetingAssetRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GreetingAssetService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB

    private static final List<String> ALLOWED_IMAGE_TYPES = List.of(
            "image/png", "image/jpeg", "image/jpg", "image/webp");

    private static final List<String> ALLOWED_ATTACHMENT_TYPES = List.of(
            "application/pdf", "image/png", "image/jpeg", "image/jpg", "image/webp",
            "text/plain", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final GreetingAssetRepository assetRepository;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingOrganisationContextService contextService;

    @Value("${greetings.asset.storage-path:./data/greetings-assets}")
    private String storagePath;

    @Transactional(readOnly = true)
    public List<GreetingAssetResponse> listAssets(UserPrincipal principal, GreetingAssetType type) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        return assetRepository
                .findByOrganisation_IdAndAssetTypeOrderByCreatedAtDesc(
                        context.organisation().getId(), type)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public GreetingAssetResponse uploadAsset(UserPrincipal principal, MultipartFile file,
            GreetingAssetType type, Long occasionId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        try {
            return uploadBytes(principal, file.getOriginalFilename(), file.getContentType(),
                    file.getBytes(), type, occasionId);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read uploaded file", exception);
        }
    }

    @Transactional
    public GreetingAssetResponse uploadBytes(UserPrincipal principal, String originalFilename,
            String contentType, byte[] bytes, GreetingAssetType type, Long occasionId) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("File is required");
        }
        if (bytes.length > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File must not exceed 10 MB");
        }
        if (contentType == null || contentType.isBlank()) {
            throw new IllegalArgumentException("File type could not be determined");
        }
        if (!isAllowed(type, contentType)) {
            throw new IllegalArgumentException("File type not allowed: " + contentType);
        }

        GreetingAdministratorContext context = contextService.requireAdministrator(principal);

        String safeFilename = sanitizeFilename(originalFilename);
        String storageFilename = UUID.randomUUID().toString() + "_" + safeFilename;
        Path storageDir = Paths.get(storagePath);
        try {
            Files.createDirectories(storageDir);
            Path target = storageDir.resolve(storageFilename);
            Files.write(target, bytes);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store uploaded file", exception);
        }

        GreetingAsset asset = GreetingAsset.builder()
                .organisation(context.organisation())
                .occasion(occasionId == null ? null
                        : occasionRepository.findByIdAndOrganisation_Id(occasionId,
                                context.organisation().getId())
                                .orElseThrow(() -> new GreetingNotFoundException("Greeting occasion not found")))
                .originalFilename(safeFilename)
                .storageFilename(storageFilename)
                .contentType(contentType)
                .sizeBytes((long) bytes.length)
                .assetType(type)
                .urlPath("")
                .createdBy(context.user())
                .build();
        asset = assetRepository.save(asset);
        asset.setUrlPath("/api/org-admin/greetings/assets/" + asset.getId() + "/content");
        asset = assetRepository.save(asset);
        return toResponse(asset);
    }

    @Transactional
    public void deleteAsset(UserPrincipal principal, Long assetId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingAsset asset = assetRepository
                .findById(assetId)
                .filter(a -> a.getOrganisation().getId().equals(context.organisation().getId()))
                .orElseThrow(() -> new GreetingNotFoundException("Greeting asset not found"));
        try {
            Path file = Paths.get(storagePath, asset.getStorageFilename());
            if (Files.exists(file)) {
                Files.delete(file);
            }
        } catch (IOException exception) {
            // Log and continue; database record removal is the priority
        }
        assetRepository.delete(asset);
    }

    @Transactional(readOnly = true)
    public AssetContent getAssetContent(UserPrincipal principal, Long assetId) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingAsset asset = assetRepository.findById(assetId)
                .filter(a -> a.getOrganisation().getId().equals(context.organisation().getId()))
                .orElseThrow(() -> new GreetingNotFoundException("Greeting asset not found"));
        try {
            Path file = Paths.get(storagePath, asset.getStorageFilename());
            if (!Files.exists(file)) {
                throw new GreetingNotFoundException("Greeting asset file not found");
            }
            return new AssetContent(asset.getContentType(), asset.getOriginalFilename(),
                    Files.readAllBytes(file));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read greeting asset", exception);
        }
    }

    public record AssetContent(String contentType, String originalFilename, byte[] bytes) {
    }

    @Transactional(readOnly = true)
    public AssetContent loadForSending(Long organisationId, Long assetId) {
        GreetingAsset asset = assetRepository.findById(assetId)
                .filter(a -> a.getOrganisation().getId().equals(organisationId))
                .orElse(null);
        if (asset == null) {
            return null;
        }
        try {
            Path file = Paths.get(storagePath, asset.getStorageFilename());
            if (!Files.exists(file)) {
                return null;
            }
            return new AssetContent(asset.getContentType(), asset.getOriginalFilename(),
                    Files.readAllBytes(file));
        } catch (IOException exception) {
            return null;
        }
    }

    private boolean isAllowed(GreetingAssetType type, String contentType) {
        if (GreetingAssetType.INLINE_IMAGE.equals(type)) {
            return ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase());
        }
        return ALLOWED_ATTACHMENT_TYPES.contains(contentType.toLowerCase());
    }

    private static String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "unnamed";
        }
        String name = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.length() > 120) {
            name = name.substring(0, 120);
        }
        return name;
    }

    private GreetingAssetResponse toResponse(GreetingAsset asset) {
        return new GreetingAssetResponse(
                asset.getId(),
                asset.getOriginalFilename(),
                asset.getContentType(),
                asset.getSizeBytes(),
                asset.getAssetType().name(),
                asset.getUrlPath(),
                asset.getCreatedAt() == null ? null : asset.getCreatedAt().toString());
    }
}
