# Scénarios de test et résultats attendus

## Flags Unleash

Précondition : démarrer Unleash et l'API avec `make compose-up`, puis créer les
flags dans le projet par défaut et les activer dans l'environnement de test.

| Flag | Endpoint | Désactivé | Activé |
| --- | --- | --- | --- |
| `new_student_search` | `GET /api/students/search/advanced?name=Sara&city=Casablanca` | `404` | `200`, résultat de Sara |
| `new_student_dashboard` | `GET /api/students/dashboard` | `404` | `200`, données du tableau de bord |
| `student_export` | `GET /api/students/export?format=csv` | `404` | `200`, export CSV |

Consulter l'état de tous les flags avec `GET /api/features`. Le changement
d'état doit être visible dans l'interface ou l'API après la synchronisation
Unleash, sans redémarrer l'application.

## Ciblage par identifiant utilisateur

Créer une stratégie Unleash de ciblage des identifiants `amine,sara` sur un flag
activé, par exemple `new_student_dashboard`. Comparer les appels :

```powershell
curl.exe -i -H "X-User-Id: amine" "http://localhost:8080/api/students/dashboard"
curl.exe -i -H "X-User-Id: omar" "http://localhost:8080/api/students/dashboard"
```

Le résultat attendu est `200` pour un identifiant ciblé et `404` pour un
identifiant non ciblé. `GET /api/features?userId=amine` permet aussi de vérifier
les flags évalués pour ce contexte.

## Deux versions dans Kind

Précondition : le cluster Kind `tp-k8s` est actif et `make kind-up` a réussi.

1. `GET http://localhost:8081/api/version` retourne `v1`.
2. `GET http://localhost:8082/api/version` retourne `v2`.
3. Les deux endpoints protégés par Unleash répondent selon l'état du flag et
   le contexte utilisateur.

Ce parcours expose deux services distincts ; il ne réalise pas de progression
automatique du trafic.

## Canary progressif avec Flagger

Précondition : `make k8s-up` a réussi, l'Ingress est accessible sur le port
forward et du trafic est envoyé pendant l'analyse.

1. Avant le changement, `GET /api/version` retourne `v1`.
2. `make canary-v2` déclenche le déploiement de l'image v2.
3. `make canary-watch` montre l'état de la ressource Canary.
4. Pendant la progression, les réponses peuvent provenir de v1 ou v2.
5. Si les métriques réussissent, Flagger promeut la v2 ; l'endpoint doit alors
   retourner `v2`.

La durée et les seuils dépendent de `interval`, `stepWeight` et `threshold`
dans `kubernetes/flagger/canary.yaml`.

## Tests automatisés

Exécuter les tests du projet avec :

```powershell
mvn -f app/pom.xml test
```
