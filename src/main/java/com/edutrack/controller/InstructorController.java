package com.edutrack.controller;

import com.edutrack.dto.response.InstructorDashboardResponse;
import com.edutrack.security.UserPrincipal;
import com.edutrack.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/instructors/me")
@RequiredArgsConstructor
@Tag(name = "Instructor Dashboard", description = "Instructor-specific dashboard and course stats")
@SecurityRequirement(name = "bearerAuth")
public class InstructorController {

    private final DashboardService dashboardService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get instructor dashboard with published courses, student count, and per-course stats")
    public ResponseEntity<InstructorDashboardResponse> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(dashboardService.getInstructorDashboard(principal.getId()));
    }
}
