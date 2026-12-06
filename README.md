# Déploiement Canary et Feature Flags

Mini-projet DevOps autour d'une API Spring Boot de gestion d'étudiants. Il
présente :

- **Feature flags avec Unleash** : activer ou désactiver la recherche avancée,
  le tableau de bord et l'export sans reconstruire ni redéployer l'application.
- **Déploiement canary avec Kubernetes et Flagger** : faire évoluer l'API de v1
  vers v2 progressivement, en observant les versions servies et les métriques.
- **Déploiement statique sur Kind** : comparer directement les services v1 et v2.

Les étudiants sont conservés en mémoire dans l'API. PostgreSQL est utilisé par
Unleash pour ses données, pas comme base de données de l'application.

## Prérequis

- Docker Desktop avec Docker Compose
- Java 21 et Maven (ou `mvn` accessible dans le terminal)
- Pour la partie canary : Minikube, `kubectl`, Helm et GNU Make

## Démonstration locale : Unleash et le feature flag

Depuis la racine du dépôt :

```powershell
make compose-up
```

Cette commande construit l'API et démarre l'API, Unleash et PostgreSQL. Ouvrir
l'interface à [http://localhost:8080](http://localhost:8080) et Unleash à
[http://localhost:4242](http://localhost:4242). Créer les flags
`new_student_search`, `new_student_dashboard` et `student_export` dans le projet
par défaut, puis activer les fonctionnalités à démontrer.

Vérifier la version :

```powershell
make test
```

Tester la recherche avancée (elle répond `404` lorsque le flag est désactivé,
puis renvoie le résultat quand il est activé) :

```powershell
curl.exe -i "http://localhost:8080/api/students/search/advanced?name=Sara&city=Casablanca"
```

Arrêter la démo sans supprimer les données persistées d'Unleash :

```powershell
make compose-down
```

## Démonstration Kind : comparaison v1/v2

Avec un cluster Kind existant nommé `tp-k8s` :

```powershell
make kind-up
make k8s-status
```

Dans deux terminaux, lancer `make k8s-port-stable` et `make kind-port-canary`,
puis comparer `http://localhost:8081` et `http://localhost:8082`. Ce parcours
sert les versions séparément ; il ne fait pas de répartition progressive.

## Démonstration Minikube : déploiement canary

```powershell
make k8s-up
make k8s-status
```

Dans un premier terminal, transférer le port de l'Ingress :

```powershell
make k8s-port-ingress
```

Dans d'autres terminaux, lancer `make canary-watch` et `make traffic`, puis
déclencher la mise à jour :

```powershell
make canary-v2
```

Le trafic continu affiche la version de chaque réponse. Flagger analyse la
progression et promeut la v2 si les contrôles configurés réussissent. La
configuration du canary se trouve dans `kubernetes/flagger/canary.yaml`.

Arrêter le trafic avec `Ctrl+C`. Pour supprimer le déploiement applicatif et
garder l'infrastructure Minikube, NGINX et Flagger :

```powershell
make reset
```

Les cibles Kubernetes démarrent PostgreSQL et Unleash avec `make unleash-up` ;
les pods utilisent cette instance pour évaluer les mêmes flags. Les identifiants
et jetons fournis sont des valeurs de développement uniquement, à ne pas
réutiliser en production.

Voir le [guide de déploiement](docs/deployment-guide.md) et les
[scénarios de test](docs/test-scenarios.md) pour le déroulé détaillé.
