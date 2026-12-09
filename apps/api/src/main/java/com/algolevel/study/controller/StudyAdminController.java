package com.algolevel.study.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.security.AccessTokenAuthenticator;
import com.algolevel.study.dto.StudyDtos.GenerateInvitesRequest;
import com.algolevel.study.dto.StudyDtos.InviteSummary;
import com.algolevel.study.service.StudyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/study")
@Tag(name = "Study Admin", description = "Admin endpoints for generating single-use study invites")
public class StudyAdminController {

    private final StudyService studyService;

    public StudyAdminController(StudyService studyService) {
        this.studyService = studyService;
    }

    @PostMapping("/invites")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Generate a batch of single-use study invite codes")
    public ApiResponse<List<InviteSummary>> generateInvites(
            @Valid @RequestBody GenerateInvitesRequest body, Authentication authentication) {
        UUID adminId = null;
        if (authentication != null
                && authentication.getPrincipal()
                        instanceof AccessTokenAuthenticator.AuthenticatedUser p) {
            adminId = p.userId();
        }
        return ApiResponse.ok(
                studyService.generateInvites(
                        body.count(), body.expiresInDays(), body.intendedGroup(), adminId));
    }
}
