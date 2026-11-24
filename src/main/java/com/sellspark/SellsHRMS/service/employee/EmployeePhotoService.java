package com.sellspark.SellsHRMS.service.employee;

import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.util.FileStorageUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Self-service profile photo storage. The caller decides whose photo is being
 * changed; no client-supplied employee id is accepted here.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeePhotoService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png");
    private static final Set<String> ALLOWED_FORMATS = Set.of("jpeg", "png");
    private static final int MAX_DIMENSION = 8000;

    private final EmployeeRepository employeeRepo;
    private final FileStorageUtils fileStorageUtils;

    @Value("${app.upload.employee-photo.max-bytes:2097152}")
    private long maxBytes;

    @Transactional
    public String updatePhoto(Long employeeId, MultipartFile file) {
        Employee employee = employeeRepo.findByIdAndDeletedFalse(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        validateImage(file);

        String url = fileStorageUtils.saveFile(file, "employee-photos", "employee-" + employeeId);
        employee.setPhotoUrl(url);
        employeeRepo.save(employee);
        log.info("Updated profile photo for employee {}", employeeId);
        return url;
    }

    private void validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidOperationException("Please choose an image to upload.");
        }
        if (file.getSize() > maxBytes) {
            throw new InvalidOperationException(
                    "Image is too large. Maximum size is " + Math.max(1, maxBytes / (1024 * 1024)) + " MB.");
        }

        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidOperationException("Only JPG and PNG images are allowed.");
        }

        try (ImageInputStream input = ImageIO.createImageInputStream(file.getInputStream())) {
            Iterator<ImageReader> readers = input == null
                    ? List.<ImageReader>of().iterator()
                    : ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidOperationException("The file is not a valid image.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!ALLOWED_FORMATS.contains(format)) {
                    throw new InvalidOperationException("Only JPG and PNG images are allowed.");
                }
                if (reader.getWidth(0) > MAX_DIMENSION || reader.getHeight(0) > MAX_DIMENSION) {
                    throw new InvalidOperationException("Image dimensions are too large.");
                }
                boolean matches = extension.startsWith("jp") ? "jpeg".equals(format) : "png".equals(format);
                if (!matches) {
                    throw new InvalidOperationException("Image extension does not match its content.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new InvalidOperationException("The file is not a valid image.");
        }
    }

    private String extensionOf(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        return dot < 0 ? "" : originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
