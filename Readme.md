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
- Recommandations personnalisées à partir des notes, des genres et des préférences d'autres utilisateurs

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
    Eureka --> Recommendation[Recommendation Service]
    User --> Neo4j[(Neo4j)]
    Movie --> Neo4j
    Rating --> Neo4j
    Recommendation --> Neo4j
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

Le backend contient six services :

| Partie | Rôle | État |
|---|---|---|
| [Discovery Service](/backend/discovery-service) | Annuaire Eureka | Implémenté |
| [API Gateway](/backend/api-gateway) | Routage, JWT, CORS et propagation utilisateur | Implémenté |
| [User Service](/backend/user-service) | Comptes, profils, JWT, 2FA, watchlist | Implémenté |
| [Movie Service](/backend/movie-service) | Films, recherche, genres, CRUD, TMDB | Implémenté |
| [Rating Service](/backend/rating-service) | Notes utilisateur et moyennes | Implémenté |
| [Recommendation Service](/backend/recommendation-service) | Recommandations personnalisées et films similaires | Implémenté |

## Recommendation Service

Le **Recommendation Service** est présent dans le dépôt et dans Docker Compose.
Il lit le graphe Neo4j partagé et expose des endpoints protégés pour l'utilisateur
authentifié. L'interface Angular comporte une page de recommandations et affiche
aussi des films similaires depuis la fiche d'un film.

Les recommandations personnalisées combinent :

- les genres des films notés positivement par l'utilisateur (logique content-based)
- les films appréciés par des utilisateurs ayant aimé certains des mêmes films
  (logique collaborative)
- les notes moyennes de la communauté en complément du score
- un repli sur les films les mieux notés si aucun résultat personnalisé n'est trouvé
- des filtres optionnels par genre et année, avec pagination

Les routes exposées sont :

```text
GET /api/recommendation?genre=&year=&page=&size=
GET /api/recommendation/similar/{movieId}?page=&size=
```

Le gateway route `/api/recommendation/**` vers Eureka sous le nom
`RECOMMENDATION-SERVICE`. Les contrôleurs exigent une authentification.

Le service et son intégration de base sont implémentés. L'algorithme s'appuie
sur les notes positives et les genres dans Neo4j ; il ne recommande pas encore
à partir de la watchlist.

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
│   └── recommendation-service/       # recommandations personnalisées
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
make start
make app
```

Cette commande lance Docker Compose en arrière-plan, reconstruit les images,
attend que les services soient disponibles et démarre toute l'application :

- le frontend Angular servi par Caddy
- l'API Gateway
- Eureka
- Neo4j
- les services User, Movie, Rating et Recommendation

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
make start
make backend-dev
```

Cette commande démarre :

- Neo4j
- Eureka
- API Gateway
- User Service
- Movie Service
- Rating Service
- Recommendation Service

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
| `GET` | `/api/recommendation?genre=&year=&page=&size=` | Recommendation |
| `GET` | `/api/recommendation/similar/{movieId}?page=&size=` | Recommendation |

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

- Améliorer les recommandations avec les données de watchlist
- Tests automatisés backend et frontend
- Observabilité avec métriques, logs centralisés et tracing
- Isolation plus stricte des bases ou des données
- Refresh token stocké dans un cookie sécurisé HttpOnly
- Secrets et clés RSA gérés hors du dépôt
- CI/CD pour construire et publier les images

## Licence

Ajoutez ici la licence choisie pour le projet avant sa publication publique.
