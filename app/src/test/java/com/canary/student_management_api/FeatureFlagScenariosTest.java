package com.canary.student_management_api;

import com.canary.studentmanagement.StudentManagementApiApplication;
import com.canary.studentmanagement.service.FeatureFlagService;
import io.getunleash.Unleash;
import io.getunleash.UnleashContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = StudentManagementApiApplication.class)
class FeatureFlagScenariosTest {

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
    void scenarioOnOffTogglesEndpointsAndFlagsResponse() throws Exception {
        // Phase OFF
        when(featureFlagService.isAdvancedSearchEnabled(any())).thenReturn(false);
        when(featureFlagService.isNewStudentDashboardEnabled(any())).thenReturn(false);
        when(featureFlagService.isStudentExportEnabled(any())).thenReturn(false);

        mockMvc.perform(get("/api/students/search/advanced").param("name", "Amine"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/students/dashboard"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/students/export"))
                .andExpect(status().isNotFound());

        // Phase ON
        when(featureFlagService.isAdvancedSearchEnabled(any())).thenReturn(true);
        when(featureFlagService.isNewStudentDashboardEnabled(any())).thenReturn(true);
        when(featureFlagService.isStudentExportEnabled(any())).thenReturn(true);

        mockMvc.perform(get("/api/students/search/advanced").param("name", "Amine"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Amine"));
        mockMvc.perform(get("/api/students/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(5));
        mockMvc.perform(get("/api/students/export").param("format", "csv"))
                .andExpect(status().isOk());
    }

    @Test
    void scenarioUserTargetingViaHeaderAndQueryParam() throws Exception {
        Set<String> betaUsers = Set.of("amine", "sara");

        when(featureFlagService.isNewStudentDashboardEnabled(any())).thenAnswer(invocation -> {
            String userId = invocation.getArgument(0);
            return userId != null && betaUsers.contains(userId);
        });
        when(featureFlagService.isStudentExportEnabled(any())).thenAnswer(invocation -> {
            String userId = invocation.getArgument(0);
            return userId != null && betaUsers.contains(userId);
        });

        // Targeted user via X-User-Id header -> 200 OK
        mockMvc.perform(get("/api/students/dashboard").header("X-User-Id", "amine"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(5));

        // Targeted user via query param -> 200 OK
        mockMvc.perform(get("/api/students/export").param("userId", "sara").param("format", "json"))
                .andExpect(status().isOk());

        // Non-targeted user -> 404 Not Found
        mockMvc.perform(get("/api/students/dashboard").header("X-User-Id", "omar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Student dashboard is disabled"));

        // Anonymous user -> 404 Not Found
        mockMvc.perform(get("/api/students/export"))
                .andExpect(status().isNotFound());
    }

    @Test
    void scenarioProgressiveRolloutAndUnleashContextDelegation() {
        Unleash unleashMock = mock(Unleash.class);
        when(unleashMock.isEnabled(eq(FeatureFlagService.FLAG_NEW_STUDENT_DASHBOARD), any(UnleashContext.class)))
                .thenAnswer(invocation -> {
                    UnleashContext ctx = invocation.getArgument(1);
                    String uid = ctx.getUserId().orElse("");
                    // Simulate 40% gradual rollout cohort (deterministic bucket)
                    return !uid.isEmpty() && Math.floorMod(uid.hashCode(), 100) < 40;
                });

        FeatureFlagService realService = new FeatureFlagService(unleashMock);

        int enabledCount = 0;
        for (int i = 1; i <= 50; i++) {
            String userId = "student-" + i;
            boolean firstEval = realService.isNewStudentDashboardEnabled(userId);
            boolean secondEval = realService.isNewStudentDashboardEnabled(userId);
            // Stickiness: same userId must get consistent result
            assertThat(firstEval).isEqualTo(secondEval);
            if (firstEval) {
                enabledCount++;
            }
        }

        // Verify partial cohort got enabled (neither 0 nor all 50)
        assertThat(enabledCount).isGreaterThan(0).isLessThan(50);
    }
}
