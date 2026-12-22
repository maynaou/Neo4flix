.PHONY: clean-c app backend-dev down-app down-app-v test-all test-frontend test-backend frontend

# run the application 
app:
	cd backend && docker compose up -d --build --wait

# Run backend services in development mode, leaving the frontend for ng serve
backend-dev:
	cd backend && docker compose up -d --build --wait neo4j discovery-service api-gateway user-service movie-service rating-service

# Stop and remove the application containers
down-app:
	cd backend && docker compose down

# Remove all stopped containers
clean-c:
	docker rm -f $$(docker ps -aq)

# testing 
test-all: test-backend test-frontend

test-backend:
	@set -e; \
	for service in discovery-service user-service rating-service movie-service api-gateway recommendation-service; do \
	    echo "Testing $$service"; \
		(cd "backend/$$service" && chmod +x mvnw && ./mvnw clean verify) ;; \
	done

test-frontend:
	cd frontend && npm ci && npm run test

frontend:
	cd frontend && npm ci && npm start

# Stop and remove the application containers
down-app-v:
	cd backend && docker compose down -v