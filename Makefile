
# =====================================================
# STUDENT MANAGEMENT - DEVOPS CANARY PROJECT
# Docker + Minikube + Kubernetes + NGINX + Flagger
# =====================================================

# -------------------------
# GENERAL CONFIGURATION
# -------------------------

APP_NAME = student-management
VERSION ?= v1
CONTAINER_NAME = student-$(VERSION)
PORT ?= 8080
KIND_CLUSTER ?= tp-k8s

NAMESPACE = student-management
INGRESS_NAMESPACE = ingress-nginx

HOST = student.local
LOCAL_URL = http://127.0.0.1:8080

K8S_DIR = kubernetes/app
INGRESS_FILE = kubernetes/ingress/ingress.yaml
CANARY_FILE ?= kubernetes/flagger/canary.yaml
COMPOSE_FILE = docker/docker-compose.yml

# =====================================================
# HELP
# =====================================================

.PHONY: help

help:
	@echo ""
	@echo "STUDENT MANAGEMENT - DEVOPS PROJECT"
	@echo "==================================="
	@echo ""
	@echo "DOCKER / MAVEN:"
	@echo " make build          - Build Maven application"
	@echo " make docker-build   - Build Docker image"
	@echo " make build-v1       - Build image v1"
	@echo " make build-v2       - Build image v2"
	@echo " make images         - List Docker images"
	@echo " make run            - Run Docker container"
	@echo " make stop           - Stop Docker container"
	@echo " make clean          - Remove selected container"
	@echo " make compose-up     - Start Unleash and the API"
	@echo " make unleash-up     - Start only Unleash and PostgreSQL"
	@echo " make compose-down   - Stop local demo (keep data)"
	@echo " make compose-logs   - Show local demo logs"
	@echo ""
	@echo "MINIKUBE:"
	@echo " make start          - Start Minikube"
	@echo " make minikube-load  - Load images into Minikube"
	@echo " make k8s-up         - Deploy with Flagger on Minikube"
	@echo ""
	@echo "KIND:"
	@echo " make kind-load      - Load images into Kind"
	@echo " make kind-up        - Deploy stable and canary to Kind"
	@echo ""
	@echo "KUBERNETES:"
	@echo " make k8s-deploy     - Deploy application"
	@echo " make k8s-status     - Show Kubernetes status"
	@echo " make k8s-port-stable - Forward stable service"
	@echo " make k8s-port-canary - Forward canary service"
	@echo " make kind-port-canary - Forward static canary service"
	@echo " make k8s-port-ingress - Forward NGINX Ingress"
	@echo ""
	@echo "INGRESS:"
	@echo " make ingress-enable - Enable NGINX Ingress"
	@echo " make ingress-status - Check Ingress"
	@echo " make ingress-deploy - Deploy Ingress"
	@echo ""
	@echo "FLAGGER:"
	@echo " make flagger-install - Install Flagger"
	@echo " make flagger-status  - Check Flagger"
	@echo " make canary-deploy   - Apply Canary configuration"
	@echo " make canary-v2       - Trigger v2 deployment"
	@echo " make canary-watch    - Watch Canary progression"
	@echo ""
	@echo "MONITORING:"
	@echo " make prometheus      - Access Prometheus"
	@echo " make prometheus-query - Query metrics"
	@echo " make logs            - Show Flagger logs"
	@echo ""
	@echo "TESTS:"
	@echo " make test            - Test application"
	@echo " make traffic         - Send continuous traffic (Ctrl+C to stop)"
	@echo " make traffic-once    - Send 100 requests"
	@echo ""
	@echo "CLEANUP:"
	@echo " make clean-local     - Remove local containers"
	@echo " make clean-k8s       - Remove Kubernetes namespace"
	@echo " make clean-images    - Remove Docker and Minikube images"
	@echo " make reset           - Reset project deployment"
	@echo " make reset-all       - Reset project and images"
	@echo " make clean-all       - Complete project cleanup"
	@echo ""

# =====================================================
# DOCKER / MAVEN
# =====================================================

.PHONY: build docker-build build-v1 build-v2 docker-build-all images

build:
	cd app && mvn clean package -DskipTests

docker-build:
	docker build --build-arg APP_VERSION=$(VERSION) -t $(APP_NAME):$(VERSION) ./app

build-v1: build
	$(MAKE) docker-build VERSION=v1

build-v2: build
	$(MAKE) docker-build VERSION=v2

images:
	docker images $(APP_NAME)

# =====================================================
# LOCAL DOCKER CONTAINER
# =====================================================

.PHONY: run stop clean

docker-build-all: build
	docker build --build-arg APP_VERSION=v1 -t $(APP_NAME):v1 ./app
	docker build --build-arg APP_VERSION=v2 -t $(APP_NAME):v2 ./app
.PHONY: compose-up unleash-up compose-down compose-logs

compose-up: build
	docker compose -f $(COMPOSE_FILE) up --build -d

unleash-up:
	docker compose -f $(COMPOSE_FILE) up -d db unleash

compose-down:
	docker compose -f $(COMPOSE_FILE) down

compose-logs:
	docker compose -f $(COMPOSE_FILE) logs -f

run:
	docker run -d \
		--name $(CONTAINER_NAME) \
		-p $(PORT):8080 \
		-e APP_VERSION=$(VERSION) \
		-e UNLEASH_API_URL=http://host.docker.internal:4242/api/ \
		$(APP_NAME):$(VERSION)

stop:
	-docker stop $(CONTAINER_NAME)

clean:
	-docker rm -f $(CONTAINER_NAME)

# =====================================================
# MINIKUBE
# =====================================================

.PHONY: start kind-load kind-up kind-context minikube-load

start:
	minikube start
	kubectl config use-context minikube

kind-context:
	kubectl config use-context kind-$(KIND_CLUSTER)

# Load Docker images into Kind
kind-load:
	kind load docker-image $(APP_NAME):v1 --name $(KIND_CLUSTER)
	kind load docker-image $(APP_NAME):v2 --name $(KIND_CLUSTER)

# Load Docker images into Minikube
minikube-load:
	minikube image load $(APP_NAME):v1
	minikube image load $(APP_NAME):v2

# =====================================================
# KUBERNETES DEPLOYMENT
# =====================================================

.PHONY: k8s-deploy k8s-deploy-kind k8s-status k8s-up kind-port-canary

k8s-deploy:
	kubectl apply -f $(K8S_DIR)/namespace.yaml
	kubectl apply -f $(K8S_DIR)/unleash-config.yaml
	kubectl apply -f $(K8S_DIR)/deployment-stable.yaml
	kubectl rollout status deployment/student-stable -n $(NAMESPACE) --timeout=180s
	kubectl apply -f $(K8S_DIR)/service-stable.yaml
	kubectl apply -f $(INGRESS_FILE)
	kubectl apply -f $(CANARY_FILE) -n $(NAMESPACE)

k8s-deploy-kind:
	kubectl apply -f $(K8S_DIR)/namespace.yaml
	kubectl apply -f $(K8S_DIR)/unleash-config.yaml
	kubectl apply -f $(K8S_DIR)/deployment-stable.yaml
	kubectl apply -f $(K8S_DIR)/deployment-canary.yaml
	kubectl rollout status deployment/student-stable -n $(NAMESPACE) --timeout=180s
	kubectl rollout status deployment/student-canary -n $(NAMESPACE) --timeout=180s
	kubectl apply -f $(K8S_DIR)/service-stable.yaml
	kubectl apply -f $(K8S_DIR)/service-canary.yaml

k8s-status:
	kubectl get pods -n $(NAMESPACE) -o wide
	kubectl get deployments -n $(NAMESPACE)
	kubectl get services -n $(NAMESPACE)
	kubectl get endpoints -n $(NAMESPACE)

# k8s-up: start build-v1 build-v2 minikube-load ingress-enable k8s-deploy
k8s-up: unleash-up start build-v1 build-v2 minikube-load ingress-enable flagger-install k8s-deploy

k8s-port-stable:
	kubectl port-forward -n $(NAMESPACE) service/student-stable 8081:80

k8s-port-canary:
	kubectl port-forward -n $(NAMESPACE) service/student-stable-canary 8082:80

kind-port-canary:
	kubectl port-forward -n $(NAMESPACE) service/student-canary 8082:80

# =====================================================
# NGINX INGRESS
# =====================================================

.PHONY: ingress-enable ingress-status ingress-deploy k8s-port-ingress

kind-up: unleash-up docker-build-all kind-context kind-load k8s-deploy-kind k8s-status

ingress-enable:
	minikube addons enable ingress

k8s-port-ingress:
	kubectl port-forward -n $(INGRESS_NAMESPACE) service/ingress-nginx-controller 8080:80

ingress-status:
	kubectl get pods -n $(INGRESS_NAMESPACE)
	kubectl get ingress -n $(NAMESPACE)

ingress-deploy:
	kubectl apply -f $(INGRESS_FILE)

# =====================================================
# FLAGGER
# =====================================================

.PHONY: flagger-install flagger-status canary-deploy canary-v2 canary-watch

flagger-install:
	helm repo add flagger https://flagger.app
	helm repo update
	helm upgrade --install flagger flagger/flagger \
		--namespace $(INGRESS_NAMESPACE) \
		--create-namespace \
		--set prometheus.install=true \
		--set meshProvider=nginx
	kubectl wait --for=condition=Established --timeout=60s crd/canaries.flagger.app

flagger-status:
	kubectl get pods -n $(INGRESS_NAMESPACE)
	kubectl get services -n $(INGRESS_NAMESPACE)
	kubectl get canaries -n $(NAMESPACE)

canary-deploy:
	kubectl apply -f $(CANARY_FILE) -n $(NAMESPACE)

canary-v2:
	kubectl set image deployment/student-stable \
		student-management=$(APP_NAME):v2 \
		-n $(NAMESPACE)

canary-watch:
	kubectl get canary -n $(NAMESPACE) -w

# =====================================================
# PROMETHEUS MONITORING
# =====================================================

.PHONY: prometheus prometheus-query

prometheus:
	kubectl port-forward -n $(INGRESS_NAMESPACE) \
		service/flagger-prometheus 9090:9090

prometheus-query:
	curl -G http://127.0.0.1:9090/api/v1/query \
		--data-urlencode 'query=nginx_ingress_controller_requests'

# =====================================================
# APPLICATION TESTS
# =====================================================

.PHONY: test traffic traffic-once logs

test:
	curl -fsS -H "Host: $(HOST)" $(LOCAL_URL)/api/version
	@echo ""

traffic:
	@powershell -NoProfile -Command "while ($$true) { curl.exe -fsS -H 'Host: $(HOST)' '$(LOCAL_URL)/api/version'; Write-Output ''; Start-Sleep -Milliseconds 500 }"

traffic-once:
	@powershell -NoProfile -Command "1..100 | ForEach-Object { curl.exe -fsS -H 'Host: $(HOST)' '$(LOCAL_URL)/api/version'; Write-Output '' }"

logs:
	kubectl logs deployment/flagger \
		-n $(INGRESS_NAMESPACE) --tail=50

# =====================================================
# CLEANUP AND RESET
# =====================================================

.PHONY: clean-local clean-k8s clean-images reset reset-all clean-all

# Remove local Docker containers
clean-local:
	docker compose -f $(COMPOSE_FILE) down
	-docker rm -f student-v1
	-docker rm -f student-v2

# Remove all resources from project namespace
clean-k8s:
	kubectl delete namespace $(NAMESPACE) --ignore-not-found=true

# Remove application images from local Docker
clean-docker-images:
	-docker rmi $(APP_NAME):v1
	-docker rmi $(APP_NAME):v2
	-docker rmi $(APP_NAME):local

# Remove application images from Minikube
clean-minikube-images:
	-minikube image rm $(APP_NAME):v1
	-minikube image rm $(APP_NAME):v2

# Remove images from both environments
clean-images: clean-docker-images clean-minikube-images

# Reset project but keep Minikube, NGINX, Flagger and Prometheus
reset: clean-local clean-k8s
	@echo ""
	@echo "Project reset completed."
	@echo "Infrastructure is preserved."
	@echo "Ready for a new deployment."

# Reset project and remove application images
reset-all: reset clean-images
	@echo ""
	@echo "Project and application images reset."

# Complete cleanup
# WARNING: This also removes the project Kubernetes namespace
clean-all: clean-local clean-k8s clean-images
	@echo ""
	@echo "Complete project cleanup finished."

# =====================================================
# END OF MAKEFILE
# =====================================================
