# Guide de déploiement et de démonstration

Exécuter les commandes depuis la racine du dépôt. Sous Windows, utiliser
PowerShell avec GNU Make, Docker Desktop, Java 21 et Maven. Pour Kubernetes,
installer également `kubectl`, Helm et Kind ou Minikube selon le parcours.

## 1. Démonstration locale avec Compose

1. Construire l'API et démarrer PostgreSQL, Unleash et l'application :

   ```powershell
   make compose-up
   ```

2. Ouvrir l'interface à [http://localhost:8080](http://localhost:8080) et la
   console Unleash à [http://localhost:4242](http://localhost:4242).
3. Créer/activer les flags `new_student_search`, `new_student_dashboard` et
   `student_export` dans le projet par défaut. L'application rafraîchit l'état
   des flags toutes les cinq secondes ; cliquer sur « Actualiser » pour
   actualiser immédiatement l'interface.
4. Montrer les réponses API :

   ```powershell
   curl.exe -i "http://localhost:8080/api/features"
   curl.exe -i "http://localhost:8080/api/students/search/advanced?name=Sara&city=Casablanca"
   curl.exe -i "http://localhost:8080/api/students/dashboard"
   curl.exe -i "http://localhost:8080/api/students/export?format=csv"
   ```

   Les endpoints protégés répondent `404` lorsque leur flag est désactivé et
   `200` lorsqu'il est activé.
5. Pour illustrer le ciblage utilisateur, configure la stratégie Unleash avec
   les identifiants `amine,sara`, puis compare :

   ```powershell
   curl.exe -i -H "X-User-Id: amine" "http://localhost:8080/api/students/dashboard"
   curl.exe -i -H "X-User-Id: omar" "http://localhost:8080/api/students/dashboard"
   ```

   Arrêter le parcours local avant un port-forward Kubernetes sur le port 8080 :

   ```powershell
   make compose-down
   ```

## 2. Parcours Kind : comparer les deux versions

Le parcours Kind déploie les deux versions séparément. Il ne fait pas de
répartition progressive du trafic.

1. Démarrer les services Unleash/PostgreSQL et déployer les deux versions :

   ```powershell
   make kind-up
   make k8s-status
   ```

   La cible attend un cluster Kind existant nommé `tp-k8s`.
2. Dans deux terminaux, lancer les port-forwards :

   ```powershell
   make k8s-port-stable
   ```

   ```powershell
   make kind-port-canary
   ```

3. Comparer les versions et l'interface :

   ```powershell
   curl.exe http://localhost:8081/api/version
   curl.exe http://localhost:8082/api/version
   ```

   Ouvrir également `http://localhost:8081` et `http://localhost:8082` pour
   comparer l'interface et les flags.

## 3. Parcours Minikube et Flagger : déploiement canary

1. Déployer l'infrastructure Unleash, Minikube, NGINX, Flagger et l'application :

   ```powershell
   make k8s-up
   make k8s-status
   ```

2. Dans un terminal dédié, garder le port-forward Ingress actif :

   ```powershell
   make k8s-port-ingress
   ```

3. Vérifier que la version initiale est `v1` :

   ```powershell
   make test
   ```

4. Dans deux autres terminaux, observer le canary et générer du trafic :

   ```powershell
   make canary-watch
   ```

   ```powershell
   make traffic
   ```

5. Depuis un autre terminal, déclencher la mise à jour :

   ```powershell
   make canary-v2
   ```

   Garder le trafic actif pendant l'analyse. Flagger doit promouvoir la v2 si
   les métriques réussissent ; les réponses de l'API permettent de suivre la
   progression. La durée dépend de `interval`, `threshold` et `stepWeight` dans
   `kubernetes/flagger/canary.yaml`.

6. Arrêter les commandes continues avec `Ctrl+C`. Pour réinitialiser les
   ressources applicatives en conservant Minikube, NGINX, Flagger, Prometheus
   et les images :

   ```powershell
   make reset
   ```

## Dépannage

- Journaux Compose : `make compose-logs`
- État Kubernetes : `make k8s-status`
- État Ingress : `make ingress-status`
- Journaux Flagger : `make logs`
- Métriques Prometheus : `make prometheus`, puis ouvrir
  [http://localhost:9090](http://localhost:9090)

Les credentials de démonstration dans les manifests sont destinés à un usage
local uniquement. Pour un cluster distant, adapter l'URL et le jeton dans
`kubernetes/app/unleash-config.yaml`.
