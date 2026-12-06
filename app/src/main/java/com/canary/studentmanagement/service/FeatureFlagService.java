package com.canary.studentmanagement.service;

import io.getunleash.DefaultUnleash;
import io.getunleash.Unleash;
import io.getunleash.UnleashContext;
import io.getunleash.util.UnleashConfig;
import jakarta.annotation.PreDestroy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class FeatureFlagService {

    public static final String FLAG_ADVANCED_SEARCH = "new_student_search";
    public static final String FLAG_NEW_STUDENT_DASHBOARD = "new_student_dashboard";
    public static final String FLAG_STUDENT_EXPORT = "student_export";

    private final Unleash unleash;

    @Autowired
    public FeatureFlagService(
            @Value("${unleash.api-url}") String apiUrl,
            @Value("${unleash.api-token}") String apiToken,
            @Value("${unleash.app-name}") String appName) {
        UnleashConfig config = UnleashConfig.builder()
                .appName(appName)
                .instanceId(appName + "-" + UUID.randomUUID())
                .unleashAPI(apiUrl)
                .apiKey(apiToken)
                .fetchTogglesInterval(5)
                .build();
        this.unleash = new DefaultUnleash(config);
    }

    public FeatureFlagService(Unleash unleash) {
        this.unleash = unleash;
    }

    public boolean isAdvancedSearchEnabled() {
        return isAdvancedSearchEnabled(null);
    }

    public boolean isAdvancedSearchEnabled(String userId) {
        return isFlagEnabled(FLAG_ADVANCED_SEARCH, userId);
    }

    public boolean isNewStudentDashboardEnabled() {
        return isNewStudentDashboardEnabled(null);
    }

    public boolean isNewStudentDashboardEnabled(String userId) {
        return isFlagEnabled(FLAG_NEW_STUDENT_DASHBOARD, userId);
    }

    public boolean isStudentExportEnabled() {
        return isStudentExportEnabled(null);
    }

    public boolean isStudentExportEnabled(String userId) {
        return isFlagEnabled(FLAG_STUDENT_EXPORT, userId);
    }

    public Map<String, Boolean> getAllFlags() {
        return getAllFlags(null);
    }

    public Map<String, Boolean> getAllFlags(String userId) {
        Map<String, Boolean> flags = new LinkedHashMap<>();
        flags.put(FLAG_ADVANCED_SEARCH, isAdvancedSearchEnabled(userId));
        flags.put(FLAG_NEW_STUDENT_DASHBOARD, isNewStudentDashboardEnabled(userId));
        flags.put(FLAG_STUDENT_EXPORT, isStudentExportEnabled(userId));
        return flags;
    }

    private boolean isFlagEnabled(String flagName, String userId) {
        UnleashContext context = buildContext(userId);
        return unleash.isEnabled(flagName, context);
    }

    private UnleashContext buildContext(String userId) {
        UnleashContext.Builder builder = UnleashContext.builder();
        if (userId != null && !userId.isBlank()) {
            builder.userId(userId.trim());
        }
        return builder.build();
    }

    @PreDestroy
    public void shutdown() {
        unleash.shutdown();
    }
}