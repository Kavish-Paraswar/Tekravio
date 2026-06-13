package com.edutrack.controller;

import com.edutrack.dto.response.StudentDashboardResponse;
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
@RequestMapping("/api/students/me")
@RequiredArgsConstructor
@Tag(name = "Student Dashboard", description = "Student-specific dashboard and stats")
@SecurityRequirement(name = "bearerAuth")
public class StudentController {

    private final DashboardService dashboardService;

    @GetMapping("/dashboard")
    @Operation(summary = "Get student dashboard with active enrollments, completed courses, and upcoming quizzes")
    public ResponseEntity<StudentDashboardResponse> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(dashboardService.getStudentDashboard(principal.getId()));
    }
}
