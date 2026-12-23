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
- **Future:** recommandations personnalisées de films à partir du graphe utilisateur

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

Le backend contient cinq services actuellement fonctionnels et un service de
recommandation prévu :

| Partie | Rôle | État |
|---|---|---|
| [Discovery Service](/home/abaid/Neo4flix/backend/discovery-service) | Annuaire Eureka | Implémenté |
| [API Gateway](/home/abaid/Neo4flix/backend/api-gateway) | Routage, JWT, CORS et propagation utilisateur | Implémenté |
| [User Service](/home/abaid/Neo4flix/backend/user-service) | Comptes, profils, JWT, 2FA, watchlist | Implémenté |
| [Movie Service](/home/abaid/Neo4flix/backend/movie-service) | Films, recherche, genres, CRUD, TMDB | Implémenté |
| [Rating Service](/home/abaid/Neo4flix/backend/rating-service) | Notes utilisateur et moyennes | Implémenté |
| Recommendation Service | Calcul des films recommandés | **Planifié, non implémenté** |

## Recommendation Service prévu

Le **Recommendation Service** doit être le dernier microservice de Neo4flix.
Il ne fait pas partie de la stack actuelle : aucune image, aucun dossier,
aucun endpoint ni aucun calcul de recommandation n'est encore disponible.

Sa responsabilité prévue sera de suggérer des films personnalisés à partir des
données déjà présentes dans Neo4j :

- les films ajoutés à la watchlist
- les relations utilisateur-vers-film
- les genres des films aimés
- les notes positives données par l'utilisateur
- les films vus dans des catégories similaires
- les notes et watchlists d'utilisateurs ayant des préférences proches

Une architecture réaliste serait :

```mermaid
sequenceDiagram
    participant Angular
    participant Gateway as API Gateway
    participant Eureka
    participant Recommender as Recommendation Service
    participant Neo4j

    Angular->>Gateway: GET /api/recommendations/me
    Gateway->>Eureka: Résolution RECOMMENDATION-SERVICE
    Eureka-->>Gateway: Instance disponible
    Gateway->>Recommender: JWT validé + identifiant utilisateur
    Recommender->>Neo4j: Lit watchlist, notes et genres
    Neo4j-->>Recommender: Préférences et motifs du graphe
    Recommender-->>Gateway: Films recommandés
    Gateway-->>Angular: Liste paginée
```

Le service pourrait exploiter une première logique basée sur les genres :

```cypher
MATCH (user:User {id: $userId})-[:WATCHLIST]->(movie:Movie)
MATCH (movie)-[:HAS_GENRE]->(genre:Genre)
MATCH (candidate:Movie)-[:HAS_GENRE]->(genre)
WHERE NOT (user)-[:WATCHLIST]->(candidate)
RETURN DISTINCT candidate
LIMIT 20
```

Cette requête n'est pas encore présente dans le dépôt. Elle illustre seulement
une première recommandation basée sur les genres.

Le service devra être ajouté dans les emplacements suivants :

- `backend/recommendation-service/`
- Eureka sous le nom `RECOMMENDATION-SERVICE`
- la gateway avec une route `/api/recommendations/**`
- Docker Compose comme service indépendant
- les health checks Spring Boot
- les filtres JWT et les autorisations existants
- Angular avec un nouveau service HTTP et une page ou section de résultats

Des endpoints réalistes pourraient être :

```text
GET /api/recommendations/me
GET /api/recommendations/similar/{movieId}
POST /api/recommendations/refresh
```

Le premier endpoint serait personnalisé, tandis que le second pourrait
recommander des films proches d'un film précis. Aucun de ces endpoints n'est
disponible dans l'état actuel.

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
│   └── recommendation-service/       # prévu, non encore créé
├── docker-compose.yml
├── .env.example
├── .env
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
cp .env.example .env
```

Puis remplissez au minimum :

```text
NEO4J_PASSWORD=un-mot-de-passe-local
TMDB_READ_ACCESS_TOKEN=votre-token-tmdb
ADMIN_PASSWORD=un-mot-de-passe-administrateur
```

Ne commitez jamais `.env`, les clés RSA privées, les mots de passe ou les
tokens TMDB. Si un secret a déjà été envoyé dans Git, révoquez-le et générez-en
une nouvelle valeur.

## Lancer toute l'application avec Make

Depuis la racine du dépôt :

```bash
make app
```

Cette commande lance Docker Compose en arrière-plan, reconstruit les images,
attend que les services soient disponibles et démarre toute l'application :

- le frontend Angular servi par Caddy
- l'API Gateway
- Eureka
- Neo4j
- les services User, Movie et Rating

Le frontend complet est disponible en HTTPS :

```text
https://localhost:4200
```

Caddy utilise son certificat interne local dans ce mode. Le navigateur peut
afficher un avertissement pour un certificat de développement. Acceptez cet
avertissement uniquement dans votre environnement local.

Arrêter toute la stack :

```bash
make down-app
```

Arrêter toute la stack et supprimer les volumes :

```bash
make down-app-v
```

Cette dernière commande supprime les données Neo4j et Caddy.

## Lancer le backend et le frontend séparément

Ce mode est utile pendant le développement Angular. Il laisse le frontend dans
Angular CLI afin de bénéficier du hot reload.

Dans un premier terminal, depuis la racine, lancez les services backend :

```bash
make backend-dev
```

Cette commande démarre :

- Neo4j
- Eureka
- API Gateway
- User Service
- Movie Service
- Rating Service

Dans un deuxième terminal, lancez le serveur Angular de développement :

```bash
make frontend
```

Le frontend fonctionne alors en HTTP sur :

```text
http://localhost:4200
```

Il appelle directement l'API Gateway HTTP sur :

```text
http://localhost:8888
```

[environment.development.ts](/home/abaid/Neo4flix/frontend/src/environments/environment.development.ts)
contient cette URL Gateway. Ce mode ne passe donc pas par Caddy.

## Accès locaux

| Élément | Mode Docker complet | Mode backend + frontend séparés |
|---|---|---|
| Frontend | `https://localhost:4200` | `http://localhost:4200` |
| API Gateway | `http://localhost:8888` | `http://localhost:8888` |
| Eureka | `http://localhost:8761` | `http://localhost:8761` |
| Neo4j Browser | `http://localhost:7474` | `http://localhost:7474` |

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
| `GET` | `/api/recommendations/me` | Recommendation, **planifié** |
| `GET` | `/api/recommendations/similar/{movieId}` | Recommendation, **planifié** |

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