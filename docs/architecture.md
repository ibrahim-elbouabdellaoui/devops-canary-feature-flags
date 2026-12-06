# Architecture du projet

## Application

L'application Spring Boot expose une interface web à `/` et une API REST. Les
étudiants de démonstration sont conservés en mémoire. `GET /api/version`
indique la version v1 ou v2 intégrée à l'image.

Unleash contrôle trois fonctionnalités : `new_student_search`,
`new_student_dashboard` et `student_export`. Le SDK synchronise les flags toutes
les cinq secondes et prend en compte le contexte utilisateur transmis par
`userId` ou `X-User-Id`.

## Unleash et Compose

`docker/docker-compose.yml` orchestre PostgreSQL, Unleash et l'API locale :

- PostgreSQL stocke les données d'Unleash ;
- Unleash est exposé sur le port `4242` ;
- l'API locale est exposée sur le port `8080` et joint Unleash par le nom de
  service Compose.

`make unleash-up` démarre uniquement PostgreSQL et Unleash, pour les
déploiements Kubernetes qui doivent utiliser le serveur Unleash local.

## Déploiements Kubernetes

`kubernetes/app/unleash-config.yaml` fournit l'URL Unleash via une ConfigMap et
le jeton de développement via un Secret. Les deployments injectent ces valeurs
avec `envFrom`.

Deux parcours indépendants sont disponibles :

- **Kind (`make kind-up`)** : déploie les versions stable et canary comme deux
  deployments et services distincts. Ils peuvent être testés séparément par
  port-forward ; ce parcours ne réalise pas de répartition progressive.
- **Minikube et Flagger (`make k8s-up`)** : applique le deployment stable,
  l'Ingress et la ressource `Canary`. Flagger gère le deployment candidat et
  fait progresser le trafic selon les métriques Prometheus.

Les images v1 et v2 reçoivent leur version à la construction. Le parcours
Flagger modifie l'image du deployment cible afin de déclencher l'analyse.
