package com.algolevel.user.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.exception.DomainException;
import com.algolevel.user.dto.UpdateProfileRequest;
import com.algolevel.user.dto.UserSummary;
import com.algolevel.user.service.UserAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Current user account and profile endpoints")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserAccountService userAccountService;

    public UserController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public ResponseEntity<ApiResponse<UserSummary>> me(Authentication authentication) {
        UUID userId = requireUserId(authentication);
        UserSummary summary =
                userAccountService
                        .findSummaryById(userId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "User not found",
                                                HttpStatus.NOT_FOUND,
                                                "USER_NOT_FOUND"));
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }

    @PatchMapping("/me")
    @Operation(summary = "Update the currently authenticated user's username or preferences")
    public ResponseEntity<ApiResponse<UserSummary>> updateMe(
            Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
        UUID userId = requireUserId(authentication);
        return ResponseEntity.ok(ApiResponse.ok(userAccountService.updateProfile(userId, request)));
    }

    private UUID requireUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UUID uuid) {
            return uuid;
        }
        throw new DomainException(
                "Authentication is required", HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
    }
}
