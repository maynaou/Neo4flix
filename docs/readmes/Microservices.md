# Architecture microservices de Neo4flix

Une architecture microservices sépare l'application en petits services indépendants,
chacun responsable d'un domaine métier précis.

```mermaid
flowchart LR
    A[Angular 22] --> B[Caddy]
    B --> C[API Gateway]
    C --> D[Eureka Discovery]
    D --> E[User Service]
    D --> F[Movie Service]
    D --> G[Rating Service]
    D --> H[Recommendation Service]
    E --> I[(Neo4j)]
    F --> I
    G --> I
    H --> I
```

## Services actuellement implémentés

| Service | Rôle | Port interne | État |
|---|---|---:|---|
| Discovery | Annuaire Eureka | `8761` | Implémenté |
| API Gateway | Entrée REST, JWT et routage | `8888` | Implémenté |
| User | Comptes, profils, 2FA, watchlist | `8080` | Implémenté |
| Movie | Catalogue, recherche, CRUD, TMDB | `8080` | Implémenté |
| Rating | Notes et moyennes | `8080` | Implémenté |
| Recommendation | Recommandations personnalisées et films similaires | `8080` | Implémenté |

Chaque service Spring possède son propre conteneur Docker, mais tous utilisent la
même base Neo4j dans la configuration actuelle.

## Exemple de découpage métier

```text
Utilisateur demande les films de sa watchlist
  |
  +-> Gateway vérifie le JWT
  +-> Gateway ajoute X-User-Id et X-User-Role
  +-> Eureka indique où se trouve user-service
  +-> WatchListService interroge Neo4j
  +-> Le client Angular reçoit une page de films
```

Le routage est configuré dans
[application.yml](/home/abaid/Neo4flix/backend/api-gateway/src/main/resources/application.yml):

```yaml
- id: r1
  uri: lb://USER-SERVICE
  predicates:
    Path=/api/auth/**
- id: r2
  uri: lb://MOVIE-SERVICE
  predicates:
    Path=/api/movie/**
- id: rating-service
  uri: lb://RATING-SERVICE
  predicates:
    Path=/api/rating/**
```

Le préfixe `lb://` signifie une résolution via le discovery Eureka puis l'équilibrage
de charge entre les instances disponibles.

## Gestion des responsabilités

Chaque backend suit généralement une architecture en couches :

```text
Contrôleur HTTP -> Service métier -> Repository/Neo4j -> Entités/DTO
```

Par exemple, une modification de film suit [MovieController.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/web/MovieController.java),
puise ensuite la logique dans `MovieService`, puis appelle Spring Data Neo4j.
Pour une note, [RatingController.java](/home/abaid/Neo4flix/backend/rating-service/src/main/java/com/example/rating_service/controller/RatingController.java)
reçoit la requête et délègue à [RatingService.java](/home/abaid/Neo4flix/backend/rating-service/src/main/java/com/example/rating_service/service/RatingService.java).

## Autorisations

Le User Service crée le JWT. Il contient une revendication `scope`, par exemple
`ROLE_USER` ou `ROLE_ADMIN`.

Le gateway ajoute les informations au contexte interne :

```java
headers.set("X-User-Id", jwt.getSubject());
headers.set("X-User-Role", jwt.getClaimAsString("scope"));
```

Ce code se trouve dans
[AddHeadersFilter.java](/home/abaid/Neo4flix/backend/api-gateway/src/main/java/com/example/api_gateway/config/AddHeadersFilter.java).
Les autres services reconstruisent l'authentification Spring Security à partir de ces
en-têtes grâce à leurs filtres `AuthenticationFilter`.

## Avantages pour Neo4flix

- User, Movie et Rating peuvent évoluer séparément.
- Une rupture du catalogue ne remplace pas complètement l'authentification.
- Le frontend ne connaît pas les adresses internes des conteneurs.
- Eureka permet de résoudre les nouveaux services sans IP écrite en dur.
- Les contrôles d'accès métier restent proches des endpoints concernés.

## Limites actuelles

- Tous les services utilisent Neo4j, donc ils ne disposent pas encore de bases
  totalement isolées.
- Il n'y a pas encore de messaging asynchrone pour synchroniser les services.
- La résilience est limitée : aucun circuit breaker ni retry applicatif n'est visible.
- Les recommandations utilisent les notes positives, les genres et les notes
  communautaires ; la watchlist n'est pas encore intégrée au calcul.

## Recommendation Service

Le service implémenté expose `GET /api/recommendation` pour les recommandations
personnalisées et `GET /api/recommendation/similar/{movieId}` pour les films
similaires. Le flux passe par le gateway et Eureka avant d'interroger Neo4j :

```text
Angular -> Gateway -> Eureka -> Recommendation Service
                                        |
                                        +-> Neo4j
```

Il devra être ajouté à Eureka, au gateway, à Docker Compose et aux filtres JWT
comme les trois services existants. Il ne doit pas recevoir directement les
informations sensibles du mot de passe ou du refresh token.
