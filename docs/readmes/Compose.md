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

[docker-compose.yml](/home/abaid/Neo4flix/docker-compose.yml)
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

Le frontend est publié sur `https://localhost:4200` pour accéder au port Caddy 8080.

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

Créez `.env` à partir de
[.env.example](/home/abaid/Neo4flix/.env.example) :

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

Depuis la racine, configurez d'abord l'environnement :

```bash
cp .env.example .env
# Remplissez les valeurs locales
```

### Mode application complète

```bash
make start
make app
```

`make start` génère la paire RSA partagée par le User Service et l'API Gateway
avant la construction des images Docker.

Cette cible démarre tous les conteneurs, reconstruit les images et attend que
les health checks soient disponibles. Caddy sert l'application Angular en HTTPS
sur `https://localhost:4200`.

### Mode développement séparé

```bash
make start
make backend-dev
make frontend
```

`make backend-dev` démarre Neo4j, Eureka, le Gateway et les services User,
Movie et Rating. `make frontend` installe les dépendances puis lance Angular
avec `npm start`.

Dans ce mode, Angular tourne en HTTP sur `http://localhost:4200` et appelle
directement le gateway HTTP sur `http://localhost:8888`. Caddy n'est pas utilisé.

### Arrêter

```bash
make down-app
```

Supprimer explicitement les volumes lors d'une réinitialisation complète :

```bash
make down-app-v
```
