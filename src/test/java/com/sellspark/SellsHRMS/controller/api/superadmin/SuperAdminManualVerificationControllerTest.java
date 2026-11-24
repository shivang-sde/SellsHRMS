package com.sellspark.SellsHRMS.controller.api.superadmin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.dto.common.ApiResponse;
import com.sellspark.SellsHRMS.dto.verification.DocumentType;
import com.sellspark.SellsHRMS.dto.verification.ManualVerificationResponse;
import com.sellspark.SellsHRMS.dto.verification.ManualVerifyDocumentRequest;
import com.sellspark.SellsHRMS.dto.verification.ManualVerifyAllRequest;
import com.sellspark.SellsHRMS.service.verification.DocumentVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Controller-level tests for manual Super Admin KYC verification endpoints.
 * Tests authorization, request validation, and response handling.
 */
@ExtendWith(MockitoExtension.class)
class SuperAdminManualVerificationControllerTest {

    @Mock
    private DocumentVerificationService verificationService;

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    @Mock
    private UserPrincipal userPrincipal;

    @InjectMocks
    private SuperAdminManualVerificationController controller;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Long testOrgId = 1L;
    private final String testUserEmail = "superadmin@test.com";

    @BeforeEach
    void setUp() {
        // Set up security context with Super Admin user
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userPrincipal);
        when(userPrincipal.getEmail()).thenReturn(testUserEmail);
        when(authentication.isAuthenticated()).thenReturn(true);
        
        SecurityContextHolder.setContext(securityContext);
    }

    // ==================== Individual Document Verification Endpoint Tests ====================

    @Test
    void verifyDocument_ValidRequest_ReturnsSuccess() throws Exception {
        // Given
        ManualVerificationResponse mockResponse = ManualVerificationResponse.builder()
                .success(true)
                .message("PAN manually verified successfully")
                .documentType(DocumentType.PAN)
                .organisationId(testOrgId)
                .organisationName("Test Org")
                .build();
        
        when(verificationService.manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), anyString()))
                .thenReturn(mockResponse);

        ManualVerifyDocumentRequest request = new ManualVerifyDocumentRequest();
        request.setVerificationNote("Test note");

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(testOrgId, "PAN", request);

        // Then
        assertNotNull(response);
        assertTrue(response.getBody().isSuccess());
        assertEquals("PAN manually verified successfully", response.getBody().getMessage());
        assertEquals(DocumentType.PAN, response.getBody().getData().getDocumentType());
        
        verify(verificationService).manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), eq("Test note"));
    }

    @Test
    void verifyDocument_CaseInsensitiveDocumentType() throws Exception {
        // Given
        ManualVerificationResponse mockResponse = ManualVerificationResponse.builder()
                .success(true)
                .message("PAN manually verified successfully")
                .documentType(DocumentType.PAN)
                .organisationId(testOrgId)
                .organisationName("Test Org")
                .build();
        
        when(verificationService.manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), anyString()))
                .thenReturn(mockResponse);

        // When - use lowercase document type
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(testOrgId, "pan", null);

        // Then
        assertNotNull(response);
        assertTrue(response.getBody().isSuccess());
        
        verify(verificationService).manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), isNull());
    }

    @Test
    void verifyDocument_InvalidDocumentType_ReturnsClientError() throws Exception {
        // When - use invalid document type
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(testOrgId, "INVALID", null);

        // Then
        assertNotNull(response);
        assertFalse(response.getBody().isSuccess());
        assertTrue(response.getBody().getMessage().contains("Invalid document type"));
    }

    @Test
    void verifyDocument_MissingOrganisation_ReturnsClientError() throws Exception {
        // Given - service throws exception for missing organisation
        when(verificationService.manuallyVerifyDocument(anyLong(), any(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Organisation not found: 999"));

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(999L, "PAN", null);

        // Then
        assertNotNull(response);
        assertFalse(response.getBody().isSuccess());
        assertTrue(response.getBody().getMessage().contains("Organisation not found"));
    }

    @Test
    void verifyDocument_MissingDocumentInfo_ReturnsClientError() throws Exception {
        // Given - service throws exception for missing document info
        when(verificationService.manuallyVerifyDocument(anyLong(), any(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Cannot verify PAN - required document information is missing"));

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(testOrgId, "PAN", null);

        // Then
        assertNotNull(response);
        assertFalse(response.getBody().isSuccess());
        assertTrue(response.getBody().getMessage().contains("required document information is missing"));
    }

    // ==================== Verify All Documents Endpoint Tests ====================

    @Test
    void verifyAllDocuments_ValidRequest_ReturnsSuccess() throws Exception {
        // Given
        ManualVerificationResponse mockResponse = ManualVerificationResponse.builder()
                .success(true)
                .message("All documents manually verified successfully")
                .verifiedDocuments(Collections.singletonList(DocumentType.PAN))
                .organisationId(testOrgId)
                .organisationName("Test Org")
                .build();
        
        when(verificationService.manuallyVerifyAllDocuments(
                eq(testOrgId), eq(testUserEmail), anyString()))
                .thenReturn(mockResponse);

        ManualVerifyAllRequest request = new ManualVerifyAllRequest();
        request.setVerificationNote("Bulk verification");

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyAllDocuments(testOrgId, request);

        // Then
        assertNotNull(response);
        assertTrue(response.getBody().isSuccess());
        assertEquals("All documents manually verified successfully", response.getBody().getMessage());
        
        verify(verificationService).manuallyVerifyAllDocuments(
                eq(testOrgId), eq(testUserEmail), eq("Bulk verification"));
    }

    @Test
    void verifyAllDocuments_MissingRequiredInfo_ReturnsClientError() throws Exception {
        // Given - service throws exception
        when(verificationService.manuallyVerifyAllDocuments(anyLong(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Cannot verify all documents - missing required information for: AADHAAR"));

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyAllDocuments(testOrgId, null);

        // Then
        assertNotNull(response);
        assertFalse(response.getBody().isSuccess());
        assertTrue(response.getBody().getMessage().contains("missing required information"));
    }

    // ==================== Authorization Tests ====================

    @Test
    void verifyDocument_UnauthorizedUser_ThrowsAccessDenied() {
        // Given - user without SUPER_ADMIN authority
        UserPrincipal nonAdminUser = mock(UserPrincipal.class);
        when(nonAdminUser.getEmail()).thenReturn("regular.user@test.com");
        
        Authentication nonAdminAuth = mock(Authentication.class);
        when(nonAdminAuth.getPrincipal()).thenReturn(nonAdminUser);
        when(nonAdminAuth.isAuthenticated()).thenReturn(true);
        
        SecurityContext nonAdminContext = mock(SecurityContext.class);
        when(nonAdminContext.getAuthentication()).thenReturn(nonAdminAuth);
        
        SecurityContextHolder.setContext(nonAdminContext);

        // When/Then
        assertThrows(AccessDeniedException.class, () -> {
            controller.verifyDocument(testOrgId, "PAN", null);
        });
    }

    // ==================== Edge Cases ====================

    @Test
    void verifyDocument_NullRequestBody_UsesNullNote() throws Exception {
        // Given
        ManualVerificationResponse mockResponse = ManualVerificationResponse.builder()
                .success(true)
                .message("PAN manually verified successfully")
                .build();
        
        when(verificationService.manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), isNull()))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyDocument(testOrgId, "PAN", null);

        // Then
        assertNotNull(response);
        assertTrue(response.getBody().isSuccess());
        
        verify(verificationService).manuallyVerifyDocument(
                eq(testOrgId), eq(DocumentType.PAN), eq(testUserEmail), isNull());
    }

    @Test
    void verifyAllDocuments_NullRequestBody_UsesNullNote() throws Exception {
        // Given
        ManualVerificationResponse mockResponse = ManualVerificationResponse.builder()
                .success(true)
                .message("All documents manually verified successfully")
                .build();
        
        when(verificationService.manuallyVerifyAllDocuments(
                eq(testOrgId), eq(testUserEmail), isNull()))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<ApiResponse<ManualVerificationResponse>> response = 
                controller.verifyAllDocuments(testOrgId, null);

        // Then
        assertNotNull(response);
        assertTrue(response.getBody().isSuccess());
        
        verify(verificationService).manuallyVerifyAllDocuments(
                eq(testOrgId), eq(testUserEmail), isNull());
    }
}
