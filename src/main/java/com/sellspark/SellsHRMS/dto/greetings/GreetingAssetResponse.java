package com.sellspark.SellsHRMS.dto.greetings;

public record GreetingAssetResponse(
        Long id,
        String originalFilename,
        String contentType,
        Long sizeBytes,
        String assetType,
        String urlPath,
        String createdAt) {
}
