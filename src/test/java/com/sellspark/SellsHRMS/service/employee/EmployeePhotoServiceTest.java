package com.sellspark.SellsHRMS.service.employee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.sellspark.SellsHRMS.entity.Employee;
import com.sellspark.SellsHRMS.entity.Employee.EmployeeStatus;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.exception.InvalidOperationException;
import com.sellspark.SellsHRMS.exception.employee.EmployeeNotFoundException;
import com.sellspark.SellsHRMS.repository.EmployeeRepository;
import com.sellspark.SellsHRMS.util.FileStorageUtils;

@ExtendWith(MockitoExtension.class)
class EmployeePhotoServiceTest {

    @Mock
    private EmployeeRepository employeeRepo;
    @Mock
    private FileStorageUtils fileStorageUtils;

    private EmployeePhotoService service;
    private Employee employee;
    private Organisation organisation;

    @BeforeEach
    void setUp() throws Exception {
        service = new EmployeePhotoService(employeeRepo, fileStorageUtils);
        // @Value is not injected in plain Mockito tests; set the limit directly.
        java.lang.reflect.Field field = EmployeePhotoService.class.getDeclaredField("maxBytes");
        field.setAccessible(true);
        field.setLong(service, 10L * 1024 * 1024); // 10 MB, large enough for valid images
        organisation = Organisation.builder().id(1L).name("Acme").build();
        employee = Employee.builder()
                .id(42L)
                .employeeCode("EMP-42")
                .status(EmployeeStatus.ACTIVE)
                .organisation(organisation)
                .build();
    }

    private MultipartFile image(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile("photo", name, contentType, bytes);
    }

    private MultipartFile validPng() throws IOException {
        BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return image("photo.png", "image/png", out.toByteArray());
    }

    private MultipartFile validJpg() throws IOException {
        BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        return image("photo.jpg", "image/jpeg", out.toByteArray());
    }

    private MultipartFile svg() {
        return image("photo.svg", "image/svg+xml",
                "<svg xmlns='http://www.w3.org/2000/svg'><rect width='100' height='100'/></svg>".getBytes());
    }

    private MultipartFile textFile() {
        return image("notes.txt", "text/plain", "not an image".getBytes());
    }

    @Test
    void validPngIsAcceptedAndStored() throws IOException {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));
        when(fileStorageUtils.saveFile(any(MultipartFile.class), eq("employee-photos"),
                eq("employee-42"))).thenReturn("/files/hrms/employee-photos/employee-42/uuid.png");

        String url = service.updatePhoto(42L, validPng());

        assertNotNull(url);
        assertEquals("/files/hrms/employee-photos/employee-42/uuid.png", url);
        assertEquals(url, employee.getPhotoUrl());
    }

    @Test
    void validJpgIsAccepted() throws IOException {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));
        when(fileStorageUtils.saveFile(any(MultipartFile.class), any(String.class), any(String.class)))
                .thenReturn("/files/hrms/x.png");

        service.updatePhoto(42L, validJpg());
    }

    @Test
    void svgIsRejected() {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> service.updatePhoto(42L, svg()));

        assertEquals("Only JPG and PNG images are allowed.", error.getMessage());
    }

    @Test
    void nonImageFileIsRejected() {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> service.updatePhoto(42L, textFile()));

        assertEquals("Only JPG and PNG images are allowed.", error.getMessage());
    }

    @Test
    void emptyFileIsRejected() {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> service.updatePhoto(42L, image("empty.png", "image/png", new byte[0])));

        assertEquals("Please choose an image to upload.", error.getMessage());
    }

    @Test
    void oversizedImageIsRejected() throws IOException {
        setMaxBytes(service, 1); // 1 byte limit - any real image exceeds this
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> service.updatePhoto(42L, validPng()));

        assertTrue(error.getMessage().contains("Image is too large"));
    }

    private void setMaxBytes(EmployeePhotoService svc, long bytes) {
        try {
            java.lang.reflect.Field field = EmployeePhotoService.class.getDeclaredField("maxBytes");
            field.setAccessible(true);
            field.setLong(svc, bytes);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void unknownEmployeeIsRejected() {
        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.empty());

        assertThrows(EmployeeNotFoundException.class, () -> service.updatePhoto(42L, textFile()));
    }

    @Test
    void extensionMismatchIsRejected() throws IOException {
        BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        MultipartFile mislabeled = image("photo.jpg", "image/jpeg", out.toByteArray());

        when(employeeRepo.findByIdAndDeletedFalse(42L)).thenReturn(Optional.of(employee));

        InvalidOperationException error = assertThrows(InvalidOperationException.class,
                () -> service.updatePhoto(42L, mislabeled));

        assertEquals("Image extension does not match its content.", error.getMessage());
    }
}
