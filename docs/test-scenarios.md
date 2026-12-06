# Scénarios de test des Feature Flags (Étape 6)

Ce document décrit les scénarios de validation des 3 feature flags Unleash (`new_student_search`, `new_student_dashboard`, `student_export`) sur l'API Spring Boot et son interface graphique.

## Prérequis

1. Démarrer PostgreSQL et Unleash Server :
   ```powershell
   cd C:\Users\amine\canary-feature-flags\student-management-api\docker
   docker compose up -d
   ```
2. Démarrer l'application Spring Boot :
   ```powershell
   cd C:\Users\amine\canary-feature-flags\student-management-api\app
   .\mvnw.cmd spring-boot:run
   ```
3. Ouvrir :
   - **Interface graphique** : `http://localhost:8080`
   - **Console Unleash** : `http://localhost:4242`

---

## Scénario 1 : Activation / Désactivation globale (ON / OFF)

**Objectif** : Vérifier qu'une fonctionnalité peut être activée ou coupée instantanément (kill-switch) sans redémarrer l'application.

| Flag Unleash | État OFF (attendu) | État ON (attendu) |
|---|---|---|
| `new_student_search` | `GET /api/students/search/advanced` → `404` | `200 OK` + résultats filtrés |
| `new_student_dashboard` | `GET /api/students/dashboard` → `404` | `200 OK` + métriques KPI & graphiques |
| `student_export` | `GET /api/students/export?format=csv` → `404` | `200 OK` + fichier `students.csv` / `students.json` |

**Vérification PowerShell :**
```powershell
Invoke-RestMethod "http://localhost:8080/api/features"
```

---

## Scénario 2 : Ciblage d'utilisateurs (`userWithId`)

**Objectif** : Activer une nouvelle fonctionnalité uniquement pour des utilisateurs pilotes (`amine`, `sara`) avant le reste des utilisateurs (`omar`, anonyme).

1. Dans Unleash (`http://localhost:4242`), ouvrir le flag `new_student_dashboard` (ou `student_export`).
2. Activer l'environnement `development` et ajouter la stratégie **UserIDs** (`userWithId`) avec :
   - `userIds`: `amine,sara`
3. Attendre ~5 secondes (intervalle de synchronisation configuré dans `FeatureFlagService`).
4. **Tester dans l'interface graphique (`http://localhost:8080`)** :
   - Sélectionner **Contexte utilisateur (`X-User-Id`) = `amine`** → Le tableau de bord s'affiche (`200 OK`).
   - Sélectionner **Contexte utilisateur (`X-User-Id`) = `omar`** → Le tableau de bord est verrouillé (`404`).

**Vérification PowerShell :**
```powershell
# Utilisateur ciblé (200 OK)
Invoke-RestMethod "http://localhost:8080/api/students/dashboard" -Headers @{ "X-User-Id" = "amine" }

# Utilisateur non ciblé (404 Not Found)
Invoke-WebRequest "http://localhost:8080/api/students/dashboard" -Headers @{ "X-User-Id" = "omar" } -SkipHttpErrorCheck | Select-Object StatusCode
```

---

## Scénario 3 : Déploiement progressif (`flexibleRollout`)

**Objectif** : Ouvrir progressivement une fonctionnalité (ex. `student_export` ou `new_student_search`) à 25 %, puis 50 %, puis 100 % des utilisateurs tout en garantissant la cohérence par utilisateur (*stickiness* sur `userId`).

1. Dans Unleash, configurer la stratégie **Gradual rollout** (`flexibleRollout`) sur `student_export` :
   - **Rollout** : `25%` (puis `50%`, puis `100%`)
   - **Stickiness** : `userId`
2. Vérifier avec plusieurs identifiants (`user-1` à `user-20`) :
   - Un même `userId` reçoit toujours la même réponse (`200` ou `404`).
   - En augmentant le pourcentage dans Unleash, le nombre d'utilisateurs ayant accès à `/api/students/export` augmente proportionnellement jusqu'à 100 %.

**Vérification PowerShell sur un panel de 20 utilisateurs :**
```powershell
1..20 | ForEach-Object {
    $uid = "user-$_"
    $res = Invoke-RestMethod "http://localhost:8080/api/features?userId=$uid"
    [PSCustomObject]@{
        UserId = $uid
        Export = $res.flags.student_export
        Dashboard = $res.flags.new_student_dashboard
        Search = $res.flags.new_student_search
    }
} | Format-Table -AutoSize
```

---

## Tests automatisés associés

- [StudentControllerTest.java](file:///C:/Users/amine/canary-feature-flags/student-management-api/app/src/test/java/com/canary/student_management_api/StudentControllerTest.java)
- [FeatureFlagScenariosTest.java](file:///C:/Users/amine/canary-feature-flags/student-management-api/app/src/test/java/com/canary/student_management_api/FeatureFlagScenariosTest.java)
