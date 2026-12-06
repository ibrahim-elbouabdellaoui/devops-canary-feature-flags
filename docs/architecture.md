# Architecture du projet

## Vue d'ensemble

Le projet **Student Management API** associe un déploiement **Canary (`v1` Stable / `v2` Canary)** sur Kubernetes à une gestion dynamique des fonctionnalités par **Unleash Feature Flags**.

```text
[ Navigateur / GUI (/) ]
          │
          ▼
[ Kubernetes Services ]
   ├── student-stable (v1) ──┐
   └── student-canary (v2) ──┼──▶ [ Spring Boot 4.2 + Static UI ]
                             │            │
                             │            │ Polling (5s) + UnleashContext (userId)
                             ▼            ▼
                    [ ConfigMap / Secret ] ──▶ [ Unleash Server (:4242) ]
                                                        │
                                                        ▼
                                                 [ PostgreSQL 15 ]
```

## Composants principaux

1. **Application Spring Boot (`app/`)**
   - `StudentController` : API REST (`/api/version`, `/api/features`, `/api/students`, `/api/students/search`, `/api/students/search/advanced`, `/api/students/dashboard`, `/api/students/export`).
   - `FeatureFlagService` : SDK Java Unleash (`io.getunleash:unleash-client-java`) avec `UnleashContext` (`userId`) pour le ciblage et le déploiement progressif.
   - `src/main/resources/static/` : interface graphique web servie directement par l'application sur `/`.
2. **Serveur de Feature Flags (`docker/docker-compose.yml`)**
   - `unleash-server` sur le port `4242` avec PostgreSQL 15 (`unleash-db`).
   - Flags gérés : `new_student_search`, `new_student_dashboard`, `student_export`.
3. **Déploiement Kubernetes (`kubernetes/app/`)**
   - `namespace.yaml` : namespace `student-management`.
   - `unleash-config.yaml` : `ConfigMap` (`UNLEASH_API_URL`) et `Secret` (`UNLEASH_API_TOKEN`).
   - `deployment-stable.yaml` (`v1`) & `deployment-canary.yaml` (`v2`) : injectent la configuration Unleash via `envFrom`.
   - `service-stable.yaml` & `service-canary.yaml` : exposent les deux versions sur le port `80` -> `8080`.
