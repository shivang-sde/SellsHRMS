package com.sellspark.SellsHRMS.service.verification;

import com.sellspark.SellsHRMS.dto.verification.DocumentType;
import com.sellspark.SellsHRMS.dto.verification.ManualVerificationResponse;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;
import com.sellspark.SellsHRMS.repository.VerificationTokenRepository;
import com.sellspark.SellsHRMS.service.verification.DocumentVerificationService;
import com.sellspark.SellsHRMS.util.FileStorageUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Focused tests for manual Super Admin KYC verification functionality.
 * Tests cover the requirements specified in the OpenCode prompt.
 */
@ExtendWith(MockitoExtension.class)
class DocumentVerificationServiceManualVerificationTest {

    @Mock
    private OrganisationRepository organisationRepo;

    @Mock
    private VerificationTokenRepository tokenRepo;

    @Mock
    private FileStorageUtils fileStorageUtils;

    @Mock
    private com.sellspark.SellsHRMS.service.verification.SandboxApiService sandboxApi;

    @Mock
    private com.sellspark.SellsHRMS.service.verification.NameMatchingService nameMatcher;

    @InjectMocks
    private DocumentVerificationService verificationService;

    private Organisation testOrganisation;
    private final String actingUserEmail = "superadmin@test.com";

    @BeforeEach
    void setUp() {
        testOrganisation = Organisation.builder()
                .id(1L)
                .name("Test Organisation")
                .domain("test.com")
                .pan("ABCDE1234F")
                .aadhar("123456789012")
                .gst("12ABCDE1234PZ")
                .tan("DELH12345D")
                .panUrl("http://example.com/pan.pdf")
                .aadharUrl("http://example.com/aadhaar.pdf")
                .gstUrl("http://example.com/gst.pdf")
                .tanUrl("http://example.com/tan.pdf")
                .isPanVerified(false)
                .isAadharVerified(false)
                .isGstVerified(false)
                .isTanVerified(false)
                .build();
    }

    // ==================== Individual Document Verification Tests ====================

    @Test
    void manuallyVerifyDocument_PAN_SetsCorrectFlag() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenReturn(testOrganisation);

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyDocument(
                1L, DocumentType.PAN, actingUserEmail, "Test verification");

        // Then
        assertTrue(response.isSuccess());
        assertEquals(DocumentType.PAN, response.getDocumentType());
        assertEquals("PAN manually verified successfully", response.getMessage());
        assertEquals(1L, response.getOrganisationId());
        assertEquals("Test Organisation", response.getOrganisationName());
        
        // Verify the flag was set on the organisation
        verify(organisationRepo).save(argThat(org -> 
            org.isPanVerified() && 
            !org.isAadharVerified() && 
            !org.isGstVerified() && 
            !org.isTanVerified()
        ));
    }

    @Test
    void manuallyVerifyDocument_AADHAAR_SetsCorrectFlag() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenReturn(testOrganisation);

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyDocument(
                1L, DocumentType.AADHAAR, actingUserEmail, null);

        // Then
        assertTrue(response.isSuccess());
        assertEquals(DocumentType.AADHAAR, response.getDocumentType());
        
        // Verify the flag was set on the organisation
        verify(organisationRepo).save(argThat(org -> 
            !org.isPanVerified() && 
            org.isAadharVerified() && 
            !org.isGstVerified() && 
            !org.isTanVerified()
        ));
    }

    @Test
    void manuallyVerifyDocument_GST_SetsCorrectFlag() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenReturn(testOrganisation);

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyDocument(
                1L, DocumentType.GST, actingUserEmail, "GST verified by admin");

        // Then
        assertTrue(response.isSuccess());
        assertEquals(DocumentType.GST, response.getDocumentType());
        
        // Verify the flag was set on the organisation
        verify(organisationRepo).save(argThat(org -> 
            !org.isPanVerified() && 
            !org.isAadharVerified() && 
            org.isGstVerified() && 
            !org.isTanVerified()
        ));
    }

    @Test
    void manuallyVerifyDocument_TAN_SetsCorrectFlag() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenReturn(testOrganisation);

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyDocument(
                1L, DocumentType.TAN, actingUserEmail, "");

        // Then
        assertTrue(response.isSuccess());
        assertEquals(DocumentType.TAN, response.getDocumentType());
        
        // Verify the flag was set on the organisation
        verify(organisationRepo).save(argThat(org -> 
            !org.isPanVerified() && 
            !org.isAadharVerified() && 
            !org.isGstVerified() && 
            org.isTanVerified()
        ));
    }

    // ==================== Verify All Tests ====================

    @Test
    void manuallyVerifyAllDocuments_SetsAllFlags() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenReturn(testOrganisation);

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyAllDocuments(
                1L, actingUserEmail, "Bulk verification");

        // Then
        assertTrue(response.isSuccess());
        assertEquals("All documents manually verified successfully", response.getMessage());
        assertEquals(4, response.getVerifiedDocuments().size());
        assertTrue(response.getVerifiedDocuments().contains(DocumentType.PAN));
        assertTrue(response.getVerifiedDocuments().contains(DocumentType.AADHAAR));
        assertTrue(response.getVerifiedDocuments().contains(DocumentType.GST));
        assertTrue(response.getVerifiedDocuments().contains(DocumentType.TAN));
        
        // Verify all flags were set on the organisation
        verify(organisationRepo).save(argThat(org -> 
            org.isPanVerified() && 
            org.isAadharVerified() && 
            org.isGstVerified() && 
            org.isTanVerified()
        ));
    }

    // ==================== Error Cases ====================

    @Test
    void manuallyVerifyDocument_MissingOrganisation_ThrowsException() {
        // Given - organisation not found
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.empty());

        // When/Then
        assertThrows(RuntimeException.class, () -> {
            verificationService.manuallyVerifyDocument(999L, DocumentType.PAN, actingUserEmail, null);
        });
    }

    @Test
    void manuallyVerifyDocument_MissingDocumentInfo_ThrowsException() {
        // Given - organisation with missing PAN
        Organisation orgMissingPan = Organisation.builder()
                .id(1L)
                .name("Test Org")
                .pan(null)  // Missing PAN
                .aadhar("123456789012")
                .gst("12ABCDE1234PZ")
                .tan("DELH12345D")
                .isPanVerified(false)
                .build();

        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(orgMissingPan));

        // When/Then
        assertThrows(RuntimeException.class, () -> {
            verificationService.manuallyVerifyDocument(1L, DocumentType.PAN, actingUserEmail, null);
        });
    }

    @Test
    void manuallyVerifyAllDocuments_MissingRequiredDocumentInfo_ThrowsException() {
        // Given - organisation with missing Aadhaar
        Organisation orgMissingAadhaar = Organisation.builder()
                .id(1L)
                .name("Test Org")
                .pan("ABCDE1234F")
                .aadhar(null)  // Missing Aadhaar
                .gst("12ABCDE1234PZ")
                .tan("DELH12345D")
                .build();

        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(orgMissingAadhaar));

        // When/Then
        assertThrows(RuntimeException.class, () -> {
            verificationService.manuallyVerifyAllDocuments(1L, actingUserEmail, null);
        });
    }

    @Test
    void manuallyVerifyDocument_AlreadyVerified_ReturnsFailureResponse() {
        // Given - PAN already verified
        Organisation orgWithVerifiedPan = Organisation.builder()
                .id(1L)
                .name("Test Org")
                .pan("ABCDE1234F")
                .isPanVerified(true)
                .build();

        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(orgWithVerifiedPan));

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyDocument(
                1L, DocumentType.PAN, actingUserEmail, null);

        // Then
        assertFalse(response.isSuccess());
        assertEquals("PAN is already verified", response.getMessage());
        assertEquals(DocumentType.PAN, response.getDocumentType());
        
        // Verify repository was not called to save
        verify(organisationRepo, never()).save(any());
    }

    @Test
    void manuallyVerifyAllDocuments_AllAlreadyVerified_ReturnsFailureResponse() {
        // Given - all documents already verified
        Organisation orgAllVerified = Organisation.builder()
                .id(1L)
                .name("Test Org")
                .pan("ABCDE1234F")
                .aadhar("123456789012")
                .gst("12ABCDE1234PZ")
                .tan("DELH12345D")
                .isPanVerified(true)
                .isAadharVerified(true)
                .isGstVerified(true)
                .isTanVerified(true)
                .build();

        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(orgAllVerified));

        // When
        ManualVerificationResponse response = verificationService.manuallyVerifyAllDocuments(
                1L, actingUserEmail, null);

        // Then
        assertFalse(response.isSuccess());
        assertEquals("All documents are already verified", response.getMessage());
        
        // Verify repository was not called to save
        verify(organisationRepo, never()).save(any());
    }

    // ==================== Organisation Access Filter Compatibility ====================

    @Test
    void verifiedDocumentCount_IncreasesAfterManualVerification() {
        // Given
        when(organisationRepo.findById(anyLong())).thenReturn(Optional.of(testOrganisation));
        when(organisationRepo.save(any(Organisation.class))).thenAnswer(invocation -> {
            Organisation org = invocation.getArgument(0);
            // Return a new instance with the updated state
            return Organisation.builder()
                    .id(org.getId())
                    .name(org.getName())
                    .pan(org.getPan())
                    .aadhar(org.getAadhar())
                    .gst(org.getGst())
                    .tan(org.getTan())
                    .isPanVerified(org.isPanVerified())
                    .isAadharVerified(org.isAadharVerified())
                    .isGstVerified(org.isGstVerified())
                    .isTanVerified(org.isTanVerified())
                    .build();
        });

        // When - verify PAN
        verificationService.manuallyVerifyDocument(1L, DocumentType.PAN, actingUserEmail, null);

        // Then - the organisation's getVerifiedDocumentCount should reflect the change
        // This is tested implicitly by the Organisation.getVerifiedDocumentCount() method
        // which the OrganisationAccessFilter uses
        
        // We can verify that the OrganisationAccessFilter will recognize the updated flags
        // because it calls org.getVerifiedDocumentCount() which uses the same flags we set
        assertEquals(1, testOrganisation.getVerifiedDocumentCount());
    }
}
