package com.canary.studentmanagement.service;

import com.canary.studentmanagement.model.Student;
import com.canary.studentmanagement.model.StudentDashboard;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private final List<Student> students = List.of(
        new Student(1L, "Amine", "amine@gmail.com", "El Kelaa des Sraghna"),
        new Student(2L, "Youssef", "youssef@gmail.com", "Rabat"),
        new Student(3L, "Sara", "sara@gmail.com", "Casablanca"),
        new Student(4L, "Omar", "omar@gmail.com", "Tangier"),
        new Student(5L, "Salma", "salma@gmail.com", "Marrakech")
    );

    public List<Student> getAllStudents() {
        return students;
    }

    public Student getStudentById(Long id) {
        return students.stream()
                .filter(student -> student.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    // V1 : recherche classique
    public List<Student> searchStudents(String name) {
        String normalizedName = name == null ? "" : name.trim().toLowerCase();
        return students.stream()
                .filter(student ->
                    student.name().toLowerCase()
                        .contains(normalizedName))
                .toList();
    }

    // V2 : recherche avancée par nom et ville
    public List<Student> advancedSearch(String name, String city) {
        String normalizedName = name == null ? "" : name.trim().toLowerCase();
        String normalizedCity = city == null ? "" : city.trim();

        return students.stream()
                .filter(student -> normalizedName.isEmpty()
                        || student.name().toLowerCase().contains(normalizedName))
                .filter(student -> normalizedCity.isEmpty()
                        || student.city().equalsIgnoreCase(normalizedCity))
                .toList();
    }

    // Feature flag: new_student_dashboard
    public StudentDashboard getDashboard() {
        Map<String, Long> studentsByCity = students.stream()
                .collect(Collectors.groupingBy(Student::city, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        Map<String, Long> emailDomains = students.stream()
                .map(student -> extractEmailDomain(student.email()))
                .collect(Collectors.groupingBy(domain -> domain, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        String topCity = studentsByCity.keySet().stream().findFirst().orElse("N/A");
        List<String> cities = students.stream()
                .map(Student::city)
                .distinct()
                .sorted()
                .toList();

        return new StudentDashboard(
                students.size(),
                studentsByCity.size(),
                topCity,
                studentsByCity,
                emailDomains,
                cities
        );
    }

    // Feature flag: student_export
    public String exportStudentsAsCsv() {
        StringBuilder csv = new StringBuilder("id,name,email,city\n");
        for (Student student : students) {
            csv.append(student.id()).append(',')
               .append(escapeCsv(student.name())).append(',')
               .append(escapeCsv(student.email())).append(',')
               .append(escapeCsv(student.city())).append('\n');
        }
        return csv.toString();
    }

    private String extractEmailDomain(String email) {
        if (email == null || !email.contains("@")) {
            return "unknown";
        }
        return email.substring(email.indexOf('@') + 1).toLowerCase();
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}