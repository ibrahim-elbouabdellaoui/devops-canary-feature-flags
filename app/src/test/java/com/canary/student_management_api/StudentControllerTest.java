package com.canary.student_management_api;

import com.canary.studentmanagement.StudentManagementApiApplication;
import com.canary.studentmanagement.service.FeatureFlagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = StudentManagementApiApplication.class)
class StudentControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private FeatureFlagService featureFlagService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    void indexHtmlShouldBeServed() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Student Management")));
    }

    @Test
    void getFeaturesShouldReturnAllFlagStates() throws Exception {
        when(featureFlagService.getAllFlags(nullable(String.class))).thenReturn(Map.of(
                "new_student_search", true,
                "new_student_dashboard", true,
                "student_export", false
        ));

        mockMvc.perform(get("/api/features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("v1"))
                .andExpect(jsonPath("$.flags.new_student_search").value(true))
                .andExpect(jsonPath("$.flags.new_student_dashboard").value(true))
                .andExpect(jsonPath("$.flags.student_export").value(false));
    }

    @Test
    void dashboardShouldReturn404WhenDisabled() throws Exception {
        when(featureFlagService.isNewStudentDashboardEnabled(nullable(String.class))).thenReturn(false);

        mockMvc.perform(get("/api/students/dashboard"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student dashboard is disabled"));
    }

    @Test
    void dashboardShouldReturnAnalyticsWhenEnabled() throws Exception {
        when(featureFlagService.isNewStudentDashboardEnabled(nullable(String.class))).thenReturn(true);

        mockMvc.perform(get("/api/students/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(5))
                .andExpect(jsonPath("$.totalCities").value(5))
                .andExpect(jsonPath("$.studentsByCity.Rabat").value(1))
                .andExpect(jsonPath("$.emailDomains['gmail.com']").value(5));
    }

    @Test
    void exportShouldReturn404WhenDisabled() throws Exception {
        when(featureFlagService.isStudentExportEnabled(nullable(String.class))).thenReturn(false);

        mockMvc.perform(get("/api/students/export"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student export is disabled"));
    }

    @Test
    void exportCsvShouldDownloadWhenEnabled() throws Exception {
        when(featureFlagService.isStudentExportEnabled(nullable(String.class))).thenReturn(true);

        mockMvc.perform(get("/api/students/export").param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("students.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("id,name,email,city")))
                .andExpect(content().string(containsString("Amine,amine@gmail.com,El Kelaa des Sraghna")));
    }

    @Test
    void exportJsonShouldDownloadWhenEnabled() throws Exception {
        when(featureFlagService.isStudentExportEnabled(nullable(String.class))).thenReturn(true);

        mockMvc.perform(get("/api/students/export").param("format", "json"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("students.json")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].name").value("Amine"));
    }

    @Test
    void exportUnsupportedFormatShouldReturn400() throws Exception {
        when(featureFlagService.isStudentExportEnabled(nullable(String.class))).thenReturn(true);

        mockMvc.perform(get("/api/students/export").param("format", "xml"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported export format. Supported formats: csv, json"));
    }

    @Test
    void advancedSearchShouldRespectFeatureFlag() throws Exception {
        when(featureFlagService.isAdvancedSearchEnabled(nullable(String.class))).thenReturn(false);

        mockMvc.perform(get("/api/students/search/advanced")
                        .param("name", "Amine")
                        .param("city", "Rabat"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Advanced search is disabled"));

        when(featureFlagService.isAdvancedSearchEnabled(nullable(String.class))).thenReturn(true);

        mockMvc.perform(get("/api/students/search/advanced")
                        .param("name", "Youssef")
                        .param("city", "Rabat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Youssef"));
    }
}
