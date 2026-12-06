package com.canary.studentmanagement.controller;

import com.canary.studentmanagement.model.Student;
import com.canary.studentmanagement.service.StudentService;
import com.canary.studentmanagement.service.VersionService;
import com.canary.studentmanagement.service.FeatureFlagService;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class StudentController {

    private final StudentService studentService;
    private final VersionService versionService;

    private final FeatureFlagService featureFlagService;

    public StudentController(
            StudentService studentService,
            VersionService versionService,
            FeatureFlagService featureFlagService) {

        this.studentService = studentService;
        this.versionService = versionService;
        this.featureFlagService = featureFlagService;
    }

    // Identifier la version
    @GetMapping("/version")
    public Map<String, String> getVersion() {

        return Map.of(
            "version", versionService.getVersion(),
            "message", versionService.isV2()
                ? "Canary application"
                : "Stable application"
        );
    }

    // Etat des feature flags Unleash (avec contexte utilisateur optionnel pour le ciblage)
    @GetMapping("/features")
    public Map<String, Object> getFeatureFlags(
            @RequestParam(required = false) String userId,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        String effectiveUserId = resolveUserId(userId, headerUserId);
        return Map.of(
            "version", versionService.getVersion(),
            "isCanary", versionService.isV2(),
            "userId", effectiveUserId != null ? effectiveUserId : "anonymous",
            "flags", featureFlagService.getAllFlags(effectiveUserId)
        );
    }

    // Liste des étudiants
    @GetMapping("/students")
    public List<Student> getAllStudents() {
        return studentService.getAllStudents();
    }

    // Consulter un étudiant
    @GetMapping("/students/{id}")
    public ResponseEntity<Student> getStudent(
            @PathVariable Long id) {

        Student student =
                studentService.getStudentById(id);

        if (student == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(student);
    }

    // Recherche classique disponible dans V1 et V2
    @GetMapping("/students/search")
    public List<Student> searchStudents(
            @RequestParam(required = false, defaultValue = "") String name) {

        return studentService.searchStudents(name);
    }

    // Recherche avancée contrôlée par le feature flag new_student_search
    @GetMapping("/students/search/advanced")
    public ResponseEntity<?> advancedSearch(
            @RequestParam(required = false, defaultValue = "") String name,
            @RequestParam(required = false, defaultValue = "") String city,
            @RequestParam(required = false) String userId,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {

        if (!featureFlagService.isAdvancedSearchEnabled(resolveUserId(userId, headerUserId))) {
            return featureDisabledResponse("Advanced search is disabled");
        }

        return ResponseEntity.ok(
            studentService.advancedSearch(name, city)
        );
    }

    // Tableau de bord analytique contrôlé par le feature flag new_student_dashboard
    @GetMapping("/students/dashboard")
    public ResponseEntity<?> getStudentDashboard(
            @RequestParam(required = false) String userId,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {

        if (!featureFlagService.isNewStudentDashboardEnabled(resolveUserId(userId, headerUserId))) {
            return featureDisabledResponse("Student dashboard is disabled");
        }

        return ResponseEntity.ok(studentService.getDashboard());
    }

    // Export des étudiants contrôlé par le feature flag student_export
    @GetMapping("/students/export")
    public ResponseEntity<?> exportStudents(
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String userId,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {

        if (!featureFlagService.isStudentExportEnabled(resolveUserId(userId, headerUserId))) {
            return featureDisabledResponse("Student export is disabled");
        }

        String normalizedFormat = format.trim().toLowerCase();
        return switch (normalizedFormat) {
            case "csv" -> {
                byte[] csvBytes = studentService.exportStudentsAsCsv().getBytes(StandardCharsets.UTF_8);
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
                headers.setContentDisposition(ContentDisposition.attachment().filename("students.csv").build());
                yield new ResponseEntity<>(csvBytes, headers, HttpStatus.OK);
            }
            case "json" -> {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.setContentDisposition(ContentDisposition.attachment().filename("students.json").build());
                yield new ResponseEntity<>(studentService.getAllStudents(), headers, HttpStatus.OK);
            }
            default -> ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Unsupported export format. Supported formats: csv, json"));
        };
    }

    private String resolveUserId(String queryUserId, String headerUserId) {
        if (queryUserId != null && !queryUserId.isBlank()) {
            return queryUserId.trim();
        }
        if (headerUserId != null && !headerUserId.isBlank()) {
            return headerUserId.trim();
        }
        return null;
    }

    private ResponseEntity<Map<String, String>> featureDisabledResponse(String message) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", message));
    }
}