# Neo4flix

Neo4flix est une plateforme de découverte de films construite comme une application
full-stack moderne. Elle combine une interface Angular, plusieurs microservices
Spring Boot, une base orientée graphe Neo4j, Eureka, une API Gateway et Caddy.

Le projet permet de parcourir un catalogue, rechercher des films, consulter leur
fiche, gérer une watchlist, noter des films, administrer le catalogue et sécuriser
son compte avec une authentification à deux facteurs TOTP.

## Fonctionnalités principales

- Catalogue de films avec recherche, genres, année et pagination
- Fiches détaillées avec affiche, image d'arrière-plan, résumé, durée et acteurs
- Watchlist personnelle stockée dans le graphe Neo4j
- Notes utilisateur, moyennes et nombre de votes
- Création, modification et suppression de films réservées aux administrateurs
- Inscription, connexion, logout et renouvellement de session
- Authentification à deux facteurs compatible avec les applications TOTP
- Interface responsive avec animations GSAP et respect de `prefers-reduced-motion`
- Import initial du catalogue depuis TMDB

## Architecture générale

```mermaid
flowchart LR
    Browser[Navigateur] --> Caddy[Caddy :8080]
    Browser -->|Développement :4200| Angular[Angular 22]
    Angular -->|REST /api| Gateway[API Gateway :8888]
    Caddy -->|Proxy /api| Gateway
    Gateway --> Eureka[Eureka :8761]
    Eureka --> User[User Service]
    Eureka --> Movie[Movie Service]
    Eureka --> Rating[Rating Service]
    Eureka -. futur -.-> Recommendation[Recommendation Service]
    User --> Neo4j[(Neo4j)]
    Movie --> Neo4j
    Rating --> Neo4j
    Recommendation -. futur -.-> Neo4j
```

### Frontend

[Angular 22](/home/abaid/Neo4flix/frontend) fournit une SPA française comprenant :

- le catalogue et les genres
- les fiches de films
- la watchlist
- les notes
- le profil utilisateur
- la page d'inscription et de connexion
- les formulaires d'administration

L'application utilise les signaux Angular, les composants standalone, le routage
lazy, RxJS, les interceptors HTTP, les formulaires réactifs et GSAP.

### Backend

Le backend contient cinq parties fonctionnelles :

| Partie | Rôle |
|---|---|
| [Discovery Service](/home/abaid/Neo4flix/backend/discovery-service) | Annuaire Eureka |
| [API Gateway](/home/abaid/Neo4flix/backend/api-gateway) | Routage, JWT, CORS et propagation utilisateur |
| [User Service](/home/abaid/Neo4flix/backend/user-service) | Comptes, profils, JWT, 2FA, watchlist |
| [Movie Service](/home/abaid/Neo4flix/backend/movie-service) | Films, recherche, genres, CRUD, TMDB |
| [Rating Service](/home/abaid/Neo4flix/backend/rating-service) | Notes utilisateur et moyennes |

Un **Recommendation Service** est prévu comme dernier microservice. Il n'est pas
encore développé dans ce dépôt. Il devra lire des données comme la watchlist,
les genres préférés et les notes pour proposer des suggestions.

## Technologies

| Domaine | Technologies |
|---|---|
| Frontend | Angular 22, TypeScript 6, RxJS 7, GSAP, CSS, Prettier |
| Backend | Java 17, Spring Boot, Spring Security, Spring Cloud Gateway |
| Discovery | Netflix Eureka |
| Base de données | Neo4j 5, Cypher, Spring Data Neo4j |
| Sécurité | RSA, JWT, refresh tokens, SHA-256, TOTP/HMAC-SHA1 |
| Proxy et HTTPS | Caddy |
| Conteneurs | Docker et Docker Compose |
| Données externes | The Movie Database API |

## Modèle Neo4j

La relation centrale de la watchlist est :

```text
(User)-[:WATCHLIST {addedAt}]->(Movie)
```

Le catalogue ajoute également :

```text
(Actor)-[:ACTED_IN]->(Movie)
(Movie)-[:HAS_GENRE]->(Genre)
(Rating)-[:FOR_MOVIE]->(Movie)
```

Cette modélisation permet de parcourir les films, acteurs, genres et relations
des utilisateurs avec Cypher.

## Authentification

Le système combine :

- des mots de passe encodés par Spring Security
- des JWT d'accès valides cinq minutes
- des refresh tokens valides sept jours
- un stockage du hash SHA-256 des refresh tokens
- une rotation du refresh token lors du renouvellement
- une 2FA TOTP optionnelle
- des rôles `ROLE_USER` et `ROLE_ADMIN`

Le frontend ajoute le JWT aux requêtes protégées et renouvelle la session
automatiquement 15 secondes avant l'expiration de l'access token.

## Structure du dépôt

```text
Neo4flix/
├── frontend/
│   ├── src/app/
│   ├── public/
│   └── Caddyfile
├── backend/
│   ├── api-gateway/
│   ├── discovery-service/
│   ├── user-service/
│   ├── movie-service/
│   ├── rating-service/
│   └── docker-compose.yml
└── docs/
    ├── images/
    └── readmes/
```

## Prérequis

- Docker Desktop ou Docker Engine avec Docker Compose
- Git
- Node.js 22.22.3 ou supérieur pour le développement frontend
- Java 17 pour lancer les services hors Docker
- Un compte TMDB et un read access token pour importer le catalogue

## Configuration locale

Copiez le modèle d'environnement :

```bash
cp backend/.env.example backend/.env
```

Puis remplissez au minimum :

```text
NEO4J_PASSWORD=un-mot-de-passe-local
TMDB_READ_ACCESS_TOKEN=votre-token-tmdb
ADMIN_PASSWORD=un-mot-de-passe-administrateur
```

Ne commitez jamais `backend/.env`, les clés RSA privées, les mots de passe ou les
tokens TMDB. Si un secret a déjà été envoyé dans Git, révoquez-le et générez-en
une nouvelle valeur.

## Lancement avec Docker Compose

Depuis la racine du dépôt :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml up --build
```

Attendez que les health checks soient tous verts.

Accès locaux :

| Élément | URL |
|---|---|
| Frontend | `http://localhost:4200` |
| API Gateway | `http://localhost:8888` |
| Eureka | `http://localhost:8761` |
| Neo4j Browser | `http://localhost:7474` |

Arrêter la stack :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml down
```

Pour supprimer les volumes et repartir d'une base vide :

```bash
docker compose --env-file backend/.env -f backend/docker-compose.yml down -v
```

## Lancement du frontend seul

```bash
cd frontend
npm ci
npm start
```

L'application s'ouvre sur `http://localhost:4200`.
Le gateway doit être disponible sur `http://localhost:8888`.

Compilations Angular :

```bash
npm run build
npm run format:check
```

## Routes Angular

| Route | Page |
|---|---|
| `/` | Catalogue |
| `/ma-liste` | Watchlist protégée |
| `/notes` | Notes protégées |
| `/profil` | Profil et configuration 2FA protégés |
| `/genres` | Liste des genres |
| `/genres/:genre` | Films d'un genre |
| `/films/:id` | Fiche d'un film |
| `/connexion` | Connexion |
| `/inscription` | Inscription |

## Principaux endpoints

| Méthode | Endpoint | Service |
|---|---|---|
| `POST` | `/api/auth/register` | User |
| `POST` | `/api/auth/login` | User |
| `POST` | `/api/auth/refresh` | User |
| `POST` | `/api/auth/logout` | User |
| `GET` | `/api/me` | User |
| `GET` | `/api/me/watchlist/ids` | User |
| `PUT` | `/api/me/watchlist/{movieId}` | User |
| `GET` | `/api/movie/search` | Movie |
| `GET` | `/api/movie/{id}` | Movie |
| `POST` | `/api/movie` | Movie, admin |
| `PUT` | `/api/movie/{id}` | Movie, admin |
| `DELETE` | `/api/movie/{id}` | Movie, admin |
| `PUT` | `/api/rating/rate` | Rating |
| `GET` | `/api/rating/movie/{movieId}` | Rating |

## Guides techniques

- [Microservices](docs/readmes/Microservices.md)
- [Discovery Eureka](docs/readmes/Discovery.md)
- [API Gateway](docs/readmes/Gateway.md)
- [Authentification JWT](docs/readmes/Authentication.md)
- [2FA TOTP](docs/readmes/2FA_TOTP.md)
- [Neo4j](docs/readmes/Neo4j.md)
- [TMDB](docs/readmes/TMDB.md)
- [Caddy et HTTPS](docs/readmes/Caddy_Https.md)
- [Docker Compose](docs/readmes/Compose.md)
- [Cryptographie et JWT](docs/readmes/Cipher.md)

## Collaborateurs

- [Ahmed Baid](https://github.com/AhmedBaid)
- [Maynaou](https://github.com/maynaou)

## Évolutions prévues

Les prochaines étapes peuvent inclure :

- Recommendation Service basé sur les genres, notes et watchlist
- Recommandations personnalisées depuis les données Neo4j
- Tests automatisés backend et frontend
- Observabilité avec métriques, logs centralisés et tracing
- Isolation plus stricte des bases ou des données
- Refresh token stocké dans un cookie sécurisé HttpOnly
- Secrets et clés RSA gérés hors du dépôt
- CI/CD pour construire et publier les images

## Licence

Ajoutez ici la licence choisie pour le projet avant sa publication publique.