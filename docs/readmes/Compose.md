# Docker Compose

Docker Compose lance toute l'application et organise les dépendances avec
des conteneurs.

```mermaid
flowchart TB
    subgraph Docker Compose
        N[(Neo4j :7474 :7687)]
        D[Eureka :8761]
        G[API Gateway :8888]
        U[User :8080]
        M[Movie :8080]
        R[Rating :8080]
        F[Caddy/Angular :4200->8080]
    end
    F --> G
    G --> D
    G --> U
    G --> M
    G --> R
    U --> N
    M --> N
    R --> N
```

## Services configurés

[docker-compose.yml](/home/abaid/Neo4flix/backend/docker-compose.yml)
contient sept blocs applicatifs :

| Service | Image ou build | Publication |
|---|---|---|
| `neo4j` | Neo4j 5 | 7474, 7687 |
| `discovery-service` | Build local | 8761 |
| `api-gateway` | Build local | 8888 |
| `user-service` | Build local | interne |
| `movie-service` | Build local | interne |
| `rating-service` | Build local | interne |
| `frontend` | Build local | 4200 -> 8080 |

Le frontend est publié sur `http://localhost:4200` pour accéder au port Caddy 8080.

## Health checks

Les dépendances attendent les services dits `healthy` :

```yaml
depends_on:
  discovery-service:
    condition: service_healthy
```

Neo4j, Eureka, Gateway, User, Movie et Rating sont surveillés. Les endpoints
Spring utilisent `/actuator/health`, tandis que Neo4j teste un `cypher-shell`
avec les identifiants configurés.

## Volumes

```yaml
volumes:
  neo4j_data:
  caddy_data:
  caddy_config:
```

- `neo4j_data` conserve les données Neo4j.
- `caddy_data` conserve les données internes Caddy.
- `caddy_config` conserve la configuration Caddy persistante.

La suppression d'un volume supprime les données qu'il contient.

## Variables d'environnement

Créez `backend/.env` à partir de
[.env.example](/home/abaid/Neo4flix/backend/.env.example) :

```text
NEO4J_USERNAME=
NEO4J_PASSWORD=
NEO4J_DOCKER_URI=bolt://neo4j:7687
TMDB_API_KEY=
TMDB_READ_ACCESS_TOKEN=
ADMIN_USERNAME=
ADMIN_EMAIL=
ADMIN_PASSWORD=
```

## Démarrer

Depuis la racine :

```bash
cp backend/.env.example backend/.env
# Remplissez les valeurs locales
docker compose --env-file backend/.env -f backend/docker-compose.yml up --build
```

Arrêter :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml down
```

Conserver les volumes :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml down
```

Supprimer explicitement les volumes lors d'une réinitialisation complète :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml down -v
```