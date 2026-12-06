package com.sellspark.SellsHRMS.service.greetings;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkTemplateImportResponse;
import com.sellspark.SellsHRMS.dto.greetings.GreetingBulkTemplateRow;
import com.sellspark.SellsHRMS.dto.greetings.GreetingTemplateOverrideRequest;
import com.sellspark.SellsHRMS.entity.greetings.GreetingAsset;
import com.sellspark.SellsHRMS.entity.greetings.GreetingOccasion;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateAudience;
import com.sellspark.SellsHRMS.entity.greetings.GreetingTemplateMode;
import com.sellspark.SellsHRMS.repository.greetings.GreetingOccasionRepository;
import com.sellspark.SellsHRMS.repository.greetings.GreetingTemplateOverrideRepository;

import lombok.RequiredArgsConstructor;

/**
 * Imports greeting templates from HTML, a ZIP containing HTML plus images, or a
 * CSV/XLSX mapping. Every template goes through the same sanitizer as the designer.
 */
@Service
@RequiredArgsConstructor
public class GreetingBulkTemplateImportService {

    private static final Pattern IMG_SRC = Pattern.compile(
            "<img\\b[^>]*?\\bsrc\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg",
            "webp", "image/webp", "gif", "image/gif");

    private final GreetingOrganisationContextService contextService;
    private final GreetingOccasionRepository occasionRepository;
    private final GreetingTemplateOverrideRepository overrideRepository;
    private final GreetingTemplateService templateService;
    private final GreetingAssetService assetService;
    private final GreetingTemplateRenderer renderer;

    public GreetingBulkTemplateImportResponse previewSingle(UserPrincipal principal, Long occasionId,
            GreetingTemplateAudience audience, String subject, MultipartFile htmlFile,
            MultipartFile zipFile, String pastedHtml) {
        return importSingle(principal, occasionId, audience, subject, htmlFile, zipFile, pastedHtml,
                false, true);
    }

    public GreetingBulkTemplateImportResponse importSingle(UserPrincipal principal, Long occasionId,
            GreetingTemplateAudience audience, String subject, MultipartFile htmlFile,
            MultipartFile zipFile, String pastedHtml, boolean replace, boolean dryRun) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        GreetingOccasion occasion = occasionRepository
                .findByIdAndOrganisation_Id(occasionId, context.organisation().getId())
                .orElseThrow(() -> new IllegalArgumentException("Greeting occasion not found"));

        Bundle bundle = readBundle(htmlFile, zipFile);
        String html = pastedHtml;
        if (html == null || html.isBlank()) {
            html = bundle.firstHtml();
        }

        List<GreetingBulkTemplateRow> rows = new ArrayList<>();
        if (html == null || html.isBlank()) {
            rows.add(new GreetingBulkTemplateRow(1, occasion.getOccasionKey(), audience.name(),
                    subject, null, "INVALID", "HTML content is required"));
            return response(rows, false, null);
        }

        try {
            String sanitized = prepareHtml(principal, context, occasion.getId(), html, bundle);
            boolean exists = overrideExists(context, occasionId, audience);
            if (dryRun) {
                rows.add(new GreetingBulkTemplateRow(1, occasion.getOccasionKey(), audience.name(),
                        subject, null, exists ? "REPLACEMENT_REQUIRED" : "VALID", null));
                return response(rows, exists, sanitized);
            }
            if (exists && !replace) {
                rows.add(new GreetingBulkTemplateRow(1, occasion.getOccasionKey(), audience.name(),
                        subject, null, "SKIPPED", "A template already exists; confirm replacement"));
                return response(rows, true, sanitized);
            }
            templateService.saveOverride(principal, occasionId, new GreetingTemplateOverrideRequest(
                    audience, GreetingTemplateMode.CUSTOM, null, subject, sanitized));
            rows.add(new GreetingBulkTemplateRow(1, occasion.getOccasionKey(), audience.name(),
                    subject, null, "CREATED", null));
        } catch (Exception exception) {
            rows.add(new GreetingBulkTemplateRow(1, occasion.getOccasionKey(), audience.name(),
                    subject, null, "INVALID", exception.getMessage()));
        }
        return response(rows, false, null);
    }

    public GreetingBulkTemplateImportResponse importMapping(UserPrincipal principal, MultipartFile mappingFile,
            MultipartFile zipFile, boolean replace, boolean dryRun) {
        GreetingAdministratorContext context = contextService.requireAdministrator(principal);
        Bundle bundle = readBundle(null, zipFile);
        List<String[]> mapping = readMapping(mappingFile);
        if (mapping.isEmpty()) {
            throw new IllegalArgumentException("Mapping file contains no rows");
        }

        Map<String, String> uploadedImages = new HashMap<>();
        List<GreetingBulkTemplateRow> rows = new ArrayList<>();
        boolean replacementRequired = false;
        String preview = null;

        for (int i = 0; i < mapping.size(); i++) {
            String[] row = mapping.get(i);
            int rowNumber = i + 1;
            String occasionKey = field(row, 0);
            String audienceValue = field(row, 1);
            String subject = field(row, 2);
            String htmlFile = field(row, 3);
            try {
                GreetingTemplateAudience audience = GreetingTemplateAudience.valueOf(
                        audienceValue.toUpperCase(Locale.ROOT));
                GreetingOccasion occasion = occasionRepository
                        .findByOrganisation_IdAndOccasionKey(context.organisation().getId(), occasionKey)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Occasion not found for key: " + occasionKey));
                String html = htmlFile.isBlank() ? bundle.firstHtml() : bundle.text(htmlFile);
                if (html == null) {
                    throw new IllegalArgumentException("HTML file not found in ZIP: " + htmlFile);
                }
                String sanitized = prepareHtml(principal, context, occasion.getId(), html, bundle,
                        uploadedImages);
                preview = sanitized;
                boolean exists = overrideExists(context, occasion.getId(), audience);
                if (dryRun) {
                    rows.add(new GreetingBulkTemplateRow(rowNumber, occasionKey, audience.name(), subject,
                            htmlFile, exists ? "REPLACEMENT_REQUIRED" : "VALID", null));
                    replacementRequired |= exists;
                    continue;
                }
                if (exists && !replace) {
                    rows.add(new GreetingBulkTemplateRow(rowNumber, occasionKey, audience.name(), subject,
                            htmlFile, "SKIPPED", "A template already exists; confirm replacement"));
                    replacementRequired = true;
                    continue;
                }
                templateService.saveOverride(principal, occasion.getId(),
                        new GreetingTemplateOverrideRequest(audience, GreetingTemplateMode.CUSTOM,
                                null, subject, sanitized));
                rows.add(new GreetingBulkTemplateRow(rowNumber, occasionKey, audience.name(), subject,
                        htmlFile, "CREATED", null));
            } catch (Exception exception) {
                rows.add(new GreetingBulkTemplateRow(rowNumber, occasionKey, audienceValue, subject,
                        htmlFile, "INVALID", exception.getMessage()));
            }
        }
        return response(rows, replacementRequired, preview);
    }

    private String prepareHtml(UserPrincipal principal, GreetingAdministratorContext context,
            Long occasionId, String html, Bundle bundle) {
        return prepareHtml(principal, context, occasionId, html, bundle, new HashMap<>());
    }

    private String prepareHtml(UserPrincipal principal, GreetingAdministratorContext context,
            Long occasionId, String html, Bundle bundle, Map<String, String> cache) {
        Matcher matcher = IMG_SRC.matcher(html);
        StringBuilder rewritten = new StringBuilder();
        while (matcher.find()) {
            String src = matcher.group(1);
            String replacement = src;
            if (!src.startsWith("http://") && !src.startsWith("https://")
                    && !src.startsWith("/api/org-admin/greetings/assets/")) {
                byte[] image = bundle.binary(src);
                if (image != null) {
                    replacement = cache.computeIfAbsent(src, key -> {
                        String contentType = imageType(key);
                        if (contentType == null) {
                            throw new IllegalArgumentException("Unsupported image type: " + key);
                        }
                        return assetService.uploadBytes(principal, key, contentType, image,
                                GreetingAsset.GreetingAssetType.INLINE_IMAGE, occasionId).urlPath();
                    });
                }
            }
            matcher.appendReplacement(rewritten, Matcher.quoteReplacement(
                    matcher.group(0).replace(src, replacement)));
        }
        matcher.appendTail(rewritten);
        return renderer.sanitizeAndValidate(rewritten.toString());
    }

    private boolean overrideExists(GreetingAdministratorContext context, Long occasionId,
            GreetingTemplateAudience audience) {
        return overrideRepository.existsByOrganisation_IdAndOccasion_IdAndAudience(
                context.organisation().getId(), occasionId, audience);
    }

    private static GreetingBulkTemplateImportResponse response(List<GreetingBulkTemplateRow> rows,
            boolean replacementRequired, String preview) {
        int created = (int) rows.stream().filter(row -> "CREATED".equals(row.status())).count();
        int skipped = (int) rows.stream().filter(row -> "SKIPPED".equals(row.status())
                || "REPLACEMENT_REQUIRED".equals(row.status())).count();
        int failed = (int) rows.stream().filter(row -> "INVALID".equals(row.status())).count();
        return new GreetingBulkTemplateImportResponse(rows.size(), created, skipped, failed,
                replacementRequired, preview, List.copyOf(rows));
    }

    private static List<String[]> readMapping(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("A CSV or XLSX mapping file is required");
        }
        try {
            String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
            List<String[]> rows = filename.endsWith(".xlsx") || filename.endsWith(".xls")
                    ? readWorkbook(file.getInputStream())
                    : parseCsv(file.getInputStream());
            if (!rows.isEmpty()) {
                String first = String.join(",", rows.get(0)).toLowerCase(Locale.ROOT);
                if (first.contains("occasionkey")) {
                    rows = rows.subList(1, rows.size());
                }
            }
            return rows;
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read mapping file", exception);
        }
    }

    private static Bundle readBundle(MultipartFile htmlFile, MultipartFile zipFile) {
        Bundle bundle = new Bundle();
        try {
            if (htmlFile != null && !htmlFile.isEmpty()) {
                bundle.texts.put(htmlFile.getOriginalFilename(), htmlFile.getBytes());
            }
            if (zipFile != null && !zipFile.isEmpty()) {
                try (ZipInputStream zip = new ZipInputStream(zipFile.getInputStream())) {
                    ZipEntry entry;
                    while ((entry = zip.getNextEntry()) != null) {
                        if (entry.isDirectory()) {
                            continue;
                        }
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        zip.transferTo(out);
                        String name = entry.getName().replace('\\', '/');
                        if (name.toLowerCase(Locale.ROOT).endsWith(".html")
                                || name.toLowerCase(Locale.ROOT).endsWith(".htm")) {
                            bundle.texts.put(name, out.toByteArray());
                        } else {
                            bundle.binaries.put(name, out.toByteArray());
                        }
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read import bundle", exception);
        }
        return bundle;
    }

    private static List<String[]> parseCsv(java.io.InputStream inputStream) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (var reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split(",", -1);
                for (int i = 0; i < fields.length; i++) {
                    fields[i] = fields[i].trim();
                    if (fields[i].startsWith("\"") && fields[i].endsWith("\"")) {
                        fields[i] = fields[i].substring(1, fields[i].length() - 1);
                    }
                }
                rows.add(fields);
            }
        }
        return rows;
    }

    private static List<String[]> readWorkbook(java.io.InputStream inputStream) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (var workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(inputStream)) {
            var sheet = workbook.getSheetAt(0);
            var formatter = new org.apache.poi.ss.usermodel.DataFormatter();
            for (var row : sheet) {
                List<String> cells = new ArrayList<>();
                int last = Math.max(row.getLastCellNum(), 4);
                for (int i = 0; i < last; i++) {
                    var cell = row.getCell(i);
                    cells.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                if (cells.stream().anyMatch(cell -> !cell.isBlank())) {
                    rows.add(cells.toArray(new String[0]));
                }
            }
        }
        return rows;
    }

    private static String imageType(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? null : IMAGE_TYPES.get(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static String field(String[] row, int index) {
        return row != null && row.length > index && row[index] != null ? row[index].trim() : "";
    }

    private static final class Bundle {
        private final Map<String, byte[]> texts = new LinkedHashMap<>();
        private final Map<String, byte[]> binaries = new LinkedHashMap<>();

        String firstHtml() {
            return texts.isEmpty() ? null : new String(texts.values().iterator().next(), StandardCharsets.UTF_8);
        }

        String text(String name) {
            byte[] bytes = texts.get(name);
            if (bytes == null) {
                bytes = texts.entrySet().stream()
                        .filter(entry -> baseName(entry.getKey()).equals(baseName(name)))
                        .map(Map.Entry::getValue)
                        .findFirst().orElse(null);
            }
            return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
        }

        byte[] binary(String src) {
            String clean = src.startsWith("./") ? src.substring(2) : src;
            byte[] bytes = binaries.get(clean);
            if (bytes == null) {
                bytes = binaries.entrySet().stream()
                        .filter(entry -> entry.getKey().endsWith(clean)
                                || baseName(entry.getKey()).equals(baseName(clean)))
                        .map(Map.Entry::getValue)
                        .findFirst().orElse(null);
            }
            return bytes;
        }

        private static String baseName(String path) {
            int slash = path.lastIndexOf('/');
            return slash < 0 ? path : path.substring(slash + 1);
        }
    }
}
