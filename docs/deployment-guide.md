# Guide d'intégration Kubernetes & Unleash (Étape 7)

Ce guide explique comment connecter le serveur **Unleash** aux déploiements Kubernetes (`student-stable` et `student-canary`).

## 1. Vérifier la configuration Unleash pour Kubernetes

Le fichier [unleash-config.yaml](file:///C:/Users/amine/canary-feature-flags/student-management-api/kubernetes/app/unleash-config.yaml) définit :
- `ConfigMap/unleash-config` : `UNLEASH_API_URL`
- `Secret/unleash-secret` : `UNLEASH_API_TOKEN`

### Cas A : Unleash tourne en local via Docker Compose (Kind / Minikube)
L'URL par défaut est déjà configurée :
```yaml
UNLEASH_API_URL: "http://host.docker.internal:4242/api/"
```

### Cas B : Cluster Kubernetes distant / déployé par un collègue
Adaptez `UNLEASH_API_URL` dans `kubernetes/app/unleash-config.yaml` avant d'appliquer les manifestes :
- Si Unleash est sur la machine de votre équipe (accessible sur le réseau) : `http://<IP_SERVEUR_UNLEASH>:4242/api/`
- Si Unleash est un service dans le même cluster Kubernetes : `http://unleash.student-management.svc.cluster.local:4242/api/`

Mettez également à jour `UNLEASH_API_TOKEN` dans `Secret/unleash-secret` si vous utilisez un jeton différent du jeton de développement.

---

## 2. Construire les images Docker (`v1` et `v2`)

Depuis la racine `student-management-api` :
```powershell
make docker-build-all
```
*(Ou manuellement depuis `student-management-api` : `cd app; .\mvnw.cmd clean package -DskipTests; cd ..; docker build -t student-management:v1 ./app; docker build -t student-management:v2 ./app`)*

---

## 3. Charger les images et déployer sur Kubernetes

### Avec Kind (cluster `tp-k8s`)
```powershell
# Démarrer le nœud Kind s'il est arrêté
docker start tp-k8s-control-plane

# Charger les images v1/v2 dans Kind et appliquer les manifestes
kind load docker-image student-management:v1 --name tp-k8s
kind load docker-image student-management:v2 --name tp-k8s
kubectl apply -f kubernetes/app/namespace.yaml
kubectl apply -f kubernetes/app/unleash-config.yaml
kubectl apply -f kubernetes/app/deployment-stable.yaml
kubectl apply -f kubernetes/app/service-stable.yaml
kubectl apply -f kubernetes/app/deployment-canary.yaml
kubectl apply -f kubernetes/app/service-canary.yaml
```
*(Ou directement `make kind-up` si `make` est installé).*

### Avec Minikube
```powershell
make k8s-up
```

---

## 4. Vérifier la connexion entre Kubernetes et Unleash

1. Contrôler l'état des pods et services :
   ```powershell
   kubectl get pods,services -n student-management
   ```
2. Vérifier les logs d'un pod pour confirmer la connexion à Unleash :
   ```powershell
   kubectl logs -n student-management deployment/student-canary
   ```
3. Ouvrir les interfaces via `port-forward` :
   - **Stable (`v1`)** : `kubectl port-forward -n student-management service/student-stable 8081:80` → `http://localhost:8081`
   - **Canary (`v2`)** : `kubectl port-forward -n student-management service/student-canary 8082:80` → `http://localhost:8082`
4. Modifier un flag dans Unleash (`http://localhost:4242`) et observer la synchronisation automatique sur `http://localhost:8081` et `http://localhost:8082`.
