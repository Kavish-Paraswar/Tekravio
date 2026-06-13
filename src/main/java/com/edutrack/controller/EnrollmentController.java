package com.edutrack.controller;

import com.edutrack.domain.entity.Enrollment;
import com.edutrack.dto.request.EnrollmentRequest;
import com.edutrack.dto.response.*;
import com.edutrack.exception.ResourceNotFoundException;
import com.edutrack.repository.EnrollmentRepository;
import com.edutrack.security.UserPrincipal;
import com.edutrack.service.CertificateService;
import com.edutrack.service.EnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.UUID;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
@Tag(name = "Enrollments", description = "Enrollment, progress, and certificate endpoints")
@SecurityRequirement(name = "bearerAuth")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final EnrollmentRepository enrollmentRepository;
    private final CertificateService certificateService;

    @PostMapping
    @Operation(summary = "Enroll a student in a course (STUDENT only)")
    public ResponseEntity<EnrollmentResponse> enroll(
            @Valid @RequestBody EnrollmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(enrollmentService.enrollStudent(principal.getId(), request.getCourseId()));
    }

    @GetMapping("/{enrollmentId}/progress")
    @Operation(summary = "Get student's progress for an enrollment")
    public ResponseEntity<ProgressResponse> getProgress(
            @PathVariable UUID enrollmentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(enrollmentService.getProgress(enrollmentId, principal.getId()));
    }

    @GetMapping("/{id}/completion-status")
    @Operation(summary = "Get completion status — returns certificate code if eligible")
    public ResponseEntity<CompletionStatusResponse> getCompletionStatus(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(enrollmentService.getCompletionStatus(id, principal.getId()));
    }

    @GetMapping("/{id}/certificate")
    @Operation(summary = "Download the certificate PDF for a completed course")
    public ResponseEntity<Resource> downloadCertificate(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal) {

        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", "id", id));

        if (!enrollment.getStudent().getId().equals(principal.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        if (enrollment.getCertificateCode() == null) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).build();
        }

        File certFile = certificateService.getCertificateFile(id.toString());
        if (!certFile.exists()) {
            // Re-generate if missing
            certificateService.generateCertificatePdf(enrollment);
        }

        Resource resource = new FileSystemResource(certFile);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"certificate-" + id + ".pdf\"")
                .body(resource);
    }
}
