package com.sellspark.SellsHRMS.notification.controller;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.sellspark.SellsHRMS.notification.dto.ConnectEmailDeliveryRequest;
import com.sellspark.SellsHRMS.notification.dto.EmailRequestDTO;
import com.sellspark.SellsHRMS.notification.enums.EmailType;
import com.sellspark.SellsHRMS.notification.enums.TemplateKey;
import com.sellspark.SellsHRMS.notification.service.ConnectEmailDeliveryService;
import com.sellspark.SellsHRMS.payload.ApiResponse;

import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;

/**
 * Internal service-to-service endpoint for Connect to request email delivery
 * through HRMS tenant-aware SMTP configuration.
 * 
 * Connect never sees SMTP credentials. HRMS validates tenant, organiser,
 * and selects the appropriate sender configuration.
 */
@RestController
@RequestMapping("/api/internal/connect")
@RequiredArgsConstructor
public class ConnectEmailDeliveryController {

    private final ConnectEmailDeliveryService deliveryService;

    /**
     * Request email delivery through HRMS tenant-aware SMTP.
     * 
     * @param request Connect email delivery request with tenant, organiser, and template details
     * @return Delivery result with status and tracking information
     */
    @PostMapping("/email-deliveries")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deliverEmail(
            @Valid @RequestBody ConnectEmailDeliveryRequest request) {

        try {
            Map<String, Object> result = deliveryService.processDelivery(request);

            return ResponseEntity.ok(ApiResponse.ok(
                    "Email delivery request processed", result));
        } catch (IllegalArgumentException e) {
            return ResponseEntity
                    .status(400)
                    .body(ApiResponse.fail(e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity
                    .status(403)
                    .body(ApiResponse.fail(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity
                    .status(500)
                    .body(ApiResponse.fail("Email delivery failed: " + e.getMessage()));
        }
    }
}