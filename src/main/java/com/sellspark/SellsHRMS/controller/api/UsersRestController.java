
package com.sellspark.SellsHRMS.controller.api;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sellspark.SellsHRMS.dto.common.ApiResponse;
import com.sellspark.SellsHRMS.dto.users.AccountantCreateRequest;
import com.sellspark.SellsHRMS.dto.users.AdminResetPasswordRequest;
import com.sellspark.SellsHRMS.dto.users.ChanagePassworrdRequest;
import com.sellspark.SellsHRMS.entity.User;
import com.sellspark.SellsHRMS.service.UserService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UsersRestController {
    private final UserService userService;

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@RequestBody ChanagePassworrdRequest request) {
        userService.changePassword(request.getEmail(), request.getCurrentPassword(), request.getNewPassword());

        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully"));
    }

    // Phase 5.7-B3: only a super admin, an organisation admin, or a user with
    // the USER_ADMIN permission may call this. The service checks the target
    // organisation too, so this guard is not the only line of defence.
    @PreAuthorize("hasAnyAuthority('SUPER_ADMIN', 'ORG_ADMIN', 'USER_ADMIN')")
    @PostMapping("/admin-reset-password")
    public ResponseEntity<ApiResponse<Void>> adminResetPassword(@RequestBody AdminResetPasswordRequest request) {
        userService.adminResetPassword(request.getUserId(), request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.ok("Password reset successfully"));
    }

}