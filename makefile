.PHONY: clean-c app backend-dev down-app down-app-v test-all test-frontend test-backend frontend start

# Generate a matching RSA key pair for the user service and API gateway
start:
	@build_dir=$$(mktemp -d); trap 'rm -rf "$$build_dir"' EXIT; \
	javac -d "$$build_dir" backend/user-service/src/main/java/com/example/user_service/GenerateKayPair.java && \
	java -cp "$$build_dir" com.example.user_service.GenerateKayPair \
		backend/user-service/src/main/resources/certs \
		backend/api-gateway/src/main/resources/certs

# run the application 
app:
	docker compose up -d --build --wait

# Run backend services in development mode, leaving the frontend for ng serve
backend-dev:
	docker compose up -d --build --wait neo4j discovery-service api-gateway user-service movie-service rating-service recommendation-service

# Stop and remove the application containers
down-app:
	docker compose down

# Remove all stopped containers
clean-c:
	docker rm -f $$(docker ps -aq)

# testing 
test-all: test-backend test-frontend

test-backend:
	@set -e; \
	for service in discovery-service user-service rating-service movie-service api-gateway recommendation-service; do \
	    echo "Testing $$service"; \
		(cd "backend/$$service" && chmod +x mvnw && ./mvnw clean verify) || exit $$?; \
	done

test-frontend:
	cd frontend && npm ci && npm run test

frontend:
	cd frontend && npm ci && npm start

# Stop and remove the application containers
down-app-v:
	docker compose down -v
