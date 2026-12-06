package com.canary.studentmanagement.model;

import java.util.List;
import java.util.Map;

public record StudentDashboard(
        int totalStudents,
        int totalCities,
        String topCity,
        Map<String, Long> studentsByCity,
        Map<String, Long> emailDomains,
        List<String> cities
) {}
