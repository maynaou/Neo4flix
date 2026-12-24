# Recommendation service — guide complet

Microservice Spring Boot de recommandation de films. Il lit le graphe Neo4j partagé
par les autres services (`User`, `Rating`, `Movie`, `Genre`) et calcule des
recommandations personnalisées. Il ne stocke aucune donnée lui-même.

---

## 1. À quoi sert ce microservice ?

Les autres services stockent les données :

- **user-service** : les utilisateurs (`(:User)`), l'auth JWT, la 2FA, la watchlist.
- **movie-service** : les films (`(:Movie)`) et leurs genres (`(:Genre)`).
- **rating-service** : les notes (`(:Rating)`) reliées aux utilisateurs et aux films.

**recommendation-service** répond à la question :

> « Quels films proposer à cet utilisateur, en se basant sur ce qu'il a aimé et sur
> les goûts d'utilisateurs qui lui ressemblent ? »

Endpoints exposés via l'API Gateway (`/api/recommendation/**`, JWT requis) :

| Méthode | URL | Rôle |
| --- | --- | --- |
| GET | `/api/recommendation?genre=&year=&page=&size=` | Recommandations personnalisées |
| GET | `/api/recommendation/similar/{movieId}?page=&size=` | Films similaires à un film |

Paramètres : `page` ≥ 0 (défaut 0), `size` entre 1 et 100 (défaut 20), `genre` et `year` optionnels.

Réponse : `PageResponse { content, page, size, totalElements, totalPages, last }` où chaque
élément contient `id, title, releaseYear, posterUrl, genres, averageRating, score, reasons`.

---

## 2. Le modèle de graphe utilisé

```
(:User {id})-[:GAVE_RATING]->(:Rating {rating})-[:FOR_MOVIE]->(:Movie)-[:HAS_GENRE]->(:Genre {name})
```

- un utilisateur **a donné** (`GAVE_RATING`) une note (`Rating`) ;
- cette note **concerne** (`FOR_MOVIE`) un film ;
- ce film **a pour genre** (`HAS_GENRE`) un ou plusieurs genres.

C'est un **graphe de propriétés** : les nœuds ont des attributs (`rating`, `title`,
`releaseYear`, `posterUrl`, `name`…), et les relations relient ces nœuds. Le moteur
exploite ces **chemins** dans le graphe.

Le service ne crée rien dans le graphe : il le **lit**.

---

## 3. Structure du code (alignée sur user-service)

```
recommendation-service/
├── pom.xml                          dépendances (Neo4j, Security, MapStruct, Lombok, tests)
├── Dockerfile                       build multi-stage (Maven → JRE 21)
├── README.md                        ce document
└── src/main/
    ├── resources/application.properties
    └── java/com/example/recommendation_service/
        ├── RecommendationServiceApplication.java   point d'entrée Spring Boot
        ├── config/
        │   ├── SecurityConfig.java                 règles de sécurité
        │   ├── AuthenticationFilter.java           lit X-User-Id / X-User-Role
        │   ├── RestAuthenticationEntryPoint.java  401 JSON
        │   └── RestAccessDeniedHandler.java       403 JSON
        ├── dto/
        │   ├── RecommendationRow.java              ligne brute venant de Cypher
        │   ├── RecommendationItem.java             item renvoyé au client
        │   └── PageResponse.java                   pagination (wrappeur de Page)
        ├── entities/
        │   ├── Movie.java                          @Node("Movie") OGM
        │   ├── Genre.java                          @Node("Genre") OGM
        │   └── Rating.java                         @Node("Rating") OGM
        ├── exception/
        │   ├── ApiError.java                       {code, message}
        │   ├── GlobalExceptionHandler.java         mapping erreurs → HTTP
        │   └── ResourceNotFoundException.java      404
        ├── mappers/
        │   └── RecommendationMapper.java           MapStruct Row → Item
        ├── repository/
        │   ├── MovieNodeRepository.java            Neo4jRepository (OGM)
        │   └── RecommendationRepository.java       requêtes Cypher + pagination
        ├── services/
        │   └── RecommendationService.java          logique métier
        └── web/
            └── RecommendationController.java       endpoints REST
```

---

## 4. Configuration et démarrage

### `application.properties`

```properties
spring.application.name=recommendation-service
server.port=8080
spring.neo4j.uri=${NEO4J_DOCKER_URI}
spring.neo4j.authentication.username=${NEO4J_USERNAME}
spring.neo4j.authentication.password=${NEO4J_PASSWORD}
spring.cloud.discovery.enabled=true
eureka.client.service-url.defaultZone=http://discovery-service:8761/eureka
management.endpoints.web.exposure.include=health
```

- Le service se connecte à Neo4j avec les variables d'environnement du compose.
- Il s'enregistre dans **Eureka** sous le nom `RECOMMENDATION-SERVICE`, ce qui permet
  au gateway de le router via `lb://RECOMMENDATION-SERVICE`.
- `/actuator/health` sert au healthcheck Docker.
- Aucun port n'est publié sur l'hôte : seul le gateway l'atteint.

### `docker-compose.yml`

```yaml
recommendation-service:
  build: ./recommendation-service
  container_name: recommendation-service
  environment:
    SPRING_NEO4J_URI: ${NEO4J_DOCKER_URI}
    SPRING_NEO4J_AUTHENTICATION_USERNAME: "${NEO4J_USERNAME}"
    SPRING_NEO4J_AUTHENTICATION_PASSWORD: "${NEO4J_PASSWORD}"
  depends_on:
    neo4j: { condition: service_healthy }
    discovery-service: { condition: service_healthy }
  healthcheck: curl http://localhost:8080/actuator/health
```

### Gateway

`api-gateway/src/main/resources/application.yml` :

```yaml
- id: recommendation-service
  uri: lb://RECOMMENDATION-SERVICE
  predicates:
    Path=/api/recommendation/**
```

---

## 5. Sécurité du service

Le service ne fait pas confiance au client : il reçoit l'identité **du gateway**.

### Flux de l'identité

```
Angular ──JWT──> Caddy ──> api-gateway (vérifie la signature RSA du JWT)
                                │ ajoute X-User-Id = sub du JWT
                                │ ajoute X-User-Role = scope du JWT
                                ▼
                        recommendation-service
                        AuthenticationFilter lit ces headers
                        → crée le SecurityContext
                        → @AuthenticationPrincipal String userId
```

### `config/AuthenticationFilter`

```java
String userId = req.getHeader("X-User-Id");
String role = req.getHeader("X-User-Role");
if (userId != null && role != null) {
    SecurityContextHolder.getContext().setAuthentication(
        new UsernamePasswordAuthenticationToken(userId, null,
            List.of(new SimpleGrantedAuthority(role))));
}
```

`OncePerRequestFilter` : à chaque requête, lit les en-têtes injectés par le gateway et
construit l'authentification Spring. Le `userId` devient le principal, injectable avec
`@AuthenticationPrincipal String userId`. Le client ne fournit jamais son `userId` dans
le body : il vient du JWT. Aucun log de ces valeurs.

### `config/SecurityConfig`

- `csrf.disable()` : API stateless à base de JWT, pas de cookies → pas de CSRF.
- `SessionCreationPolicy.STATELESS` : aucune session serveur.
- `/actuator/health` public, tout le reste `authenticated()`.
- `@EnableMethodSecurity(prePostEnabled = true)` : permet `@PreAuthorize`.
- `RestAuthenticationEntryPoint` → 401 JSON ; `RestAccessDeniedHandler` → 403 JSON.
- `AuthenticationFilter` placé avant `UsernamePasswordAuthenticationFilter`.

### Dans le controller

```java
@PreAuthorize("isAuthenticated()")
public ResponseEntity<...> getRecommendations(@AuthenticationPrincipal String userId, ...)
```

Sans en-têtes valides → 401. Le `userId` utilisé par le service est celui du JWT.

---

## 6. Les DTO

### `RecommendationRow` — sortie Cypher brute

```java
public record RecommendationRow(
        String id, String title, Integer releaseYear, String posterUrl,
        List<String> genres, Double averageRating, Double score, List<String> reasons) {}
```

### `RecommendationItem` — ce que le client reçoit

```java
public record RecommendationItem(
        String id, String title, Integer releaseYear, String posterUrl,
        List<String> genres, Double averageRating, Double score, List<String> reasons) {}
```

Même forme aujourd'hui, mais séparés pour que l'API publique évolue indépendamment du
repository ; la conversion passe par le mapper.

### `PageResponse<T>`

```java
public record PageResponse<T>(
        List<T> content, int page, int size,
        long totalElements, int totalPages, boolean last) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast());
    }
}
```

Enveloppe une `org.springframework.data.domain.Page` (même contrat que `user-service`
et `movie-service`).

---

## 7. Le mapper MapStruct

```java
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RecommendationMapper {
    RecommendationItem toItem(RecommendationRow row);
    List<RecommendationItem> toItems(List<RecommendationRow> rows);
}
```

- **MapStruct** génère à la compilation une classe `RecommendationMapperImpl` (bean Spring
  grâce à `componentModel = "spring"`).
- `toItem` copie les champs de même nom.
- `toItems` mappe une liste (utilisée via `Page.map(recommendationMapper::toItem)` dans le service).
- `unmappedTargetPolicy = ERROR` : si un champ cible n'est pas mappé, la compilation échoue
  (même convention que `UserMapper` dans user-service).

Séparation des couches : le repository produit des `RecommendationRow`, le service convertit
en `RecommendationItem` via le mapper, le controller n'expose que le DTO public.

---

## 8. Le repository Cypher (le cœur du service)

`RecommendationRepository` utilise `Neo4jClient` pour exécuter du Cypher avec des
**paramètres bindés** (`$userId`, `$genre`, `$year`, `$skip`, `$limit`). Aucune entrée
utilisateur n'est concaténée dans la requête (protection contre l'injection Cypher).
Les filtres ne sont ajoutés que sous forme de fragments statiques (`filterClause`).

### 8.1 `findRecommendations(userId, genre, year, Pageable)`

1. `countRecommendations(...)` compte les films recommandables (union content-based +
   collaborative). Si le total est 0 → bascule sur `findTopRatedFallback(...)`.
2. Sinon, exécute une requête unique `CALL { branche content-based UNION ALL branche
   collaborative }` qui fusionne les deux algorithmes **dans Cypher** :
   - `sum(score)` par film,
   - `collect(DISTINCT reason)` pour dédupliquer les raisons,
   - `ORDER BY score DESC, title ASC`,
   - `SKIP $skip LIMIT $limit` pour la pagination.
3. Retourne `new PageImpl<>(rows, pageable, total)`.

### 8.2 Content-based filtering (`CONTENT_BASED_BRANCH`)

**Concept** : si tu as aimé des films d'un genre, on te propose d'autres films de ce genre
que tu n'as pas encore notés.

```cypher
MATCH (:User {id: $userId})-[:GAVE_RATING]->(liked:Rating)-[:FOR_MOVIE]->(likedMovie:Movie)
WHERE liked.rating >= 4
MATCH (likedMovie)-[:HAS_GENRE]->(sharedGenre:Genre)<-[:HAS_GENRE]-(m:Movie)
WHERE NOT EXISTS {
        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
      }
  AND m.id <> likedMovie.id
  [AND EXISTS { MATCH (m)-[:HAS_GENRE]->(fg:Genre)
               WHERE toLower(fg.name) = toLower($genre) }]
  [AND m.releaseYear = $year]
WITH m, collect(DISTINCT sharedGenre.name) AS matchedGenres,
     count(DISTINCT likedMovie) AS likeCount
OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
WITH m, matchedGenres, likeCount, avg(r.rating) AS averageRating
RETURN m.id AS movieId, m.title AS title, m.releaseYear AS releaseYear,
       m.posterUrl AS posterUrl,
       [(m)-[:HAS_GENRE]->(g:Genre) | g.name] AS genres,
       coalesce(averageRating, 0.0) AS averageRating,
       (toFloat(size(matchedGenres)) + toFloat(likeCount) * 0.5
         + coalesce(averageRating, 0.0) * 0.25) AS score,
       [g IN matchedGenres | 'Genres similaires : ' + g] AS reasons
```

- On part des films notés ≥ 4 (« aimés »).
- On traverse `HAS_GENRE` pour trouver les genres partagés, puis les films qui les ont.
- `NOT EXISTS` exclut les films déjà notés par l'utilisateur.
- `collect` / `count` calculent les genres communs (`matchedGenres`) et le nombre de films
  aimés partageant ces genres (`likeCount`).
- `OPTIONAL MATCH` garde le film même sans note (`coalesce(..., 0.0)`).
- **Score** = `|genres communs| + 0.5 × likeCount + 0.25 × averageRating`.
- `reasons` : « Genres similaires : Drame » (compréhension de liste Cypher).

### 8.3 Collaborative filtering (`COLLABORATIVE_BRANCH`)

**Concept** : des utilisateurs qui ont aimé les mêmes films que toi sont tes « voisins ».
On te propose ce qu'ils ont aimé et que tu n'as pas vu.

```cypher
MATCH (:User {id: $userId})-[:GAVE_RATING]->(mine:Rating)-[:FOR_MOVIE]->(shared:Movie)
WHERE mine.rating >= 4
MATCH (neighbor:User)-[:GAVE_RATING]->(their:Rating)-[:FOR_MOVIE]->(shared)
WHERE neighbor.id <> $userId AND their.rating >= 4
WITH neighbor, count(DISTINCT shared) AS commonLikes
MATCH (neighbor)-[:GAVE_RATING]->(rec:Rating)-[:FOR_MOVIE]->(m:Movie)
WHERE rec.rating >= 4
  AND NOT EXISTS {
        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
      }
  [filtre genre / année]
WITH m, sum(commonLikes) AS affinity, count(DISTINCT neighbor) AS neighborCount
OPTIONAL MATCH (avgRating:Rating)-[:FOR_MOVIE]->(m)
WITH m, affinity, neighborCount, avg(avgRating.rating) AS averageRating
RETURN ...,
       (toFloat(affinity) * 0.2 + toFloat(neighborCount)
         + coalesce(averageRating, 0.0) * 0.25) AS score,
       ['Les utilisateurs qui partagent vos goûts ont aimé ce film'] AS reasons
```

- `commonLikes` = films aimés en commun → mesure l'affinité du voisin.
- On récupère les films aimés par ces voisins, en excluant ceux déjà notés par l'utilisateur.
- **Score** = `0.2 × affinity + neighborCount + 0.25 × averageRating`.

### 8.4 Fallback (`findTopRatedFallback`)

Si l'utilisateur n'a aucune note (ou aucun genre en commun), on propose les films les
mieux notés de la communauté qu'il n'a pas notés — la page n'est jamais vide.

```cypher
MATCH (m:Movie)
WHERE NOT EXISTS {
        MATCH (:User {id: $userId})-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(m)
      }
  [filtres]
OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
WITH m, avg(r.rating) AS averageRating, count(r) AS ratingCount
WHERE ratingCount > 0
RETURN ...,
       (coalesce(averageRating, 0.0) + toFloat(ratingCount) * 0.01) AS score,
       ['Parmi les films les mieux notés de la communauté'] AS reasons
ORDER BY score DESC, m.title ASC
SKIP $skip LIMIT $limit
```

- `WHERE ratingCount > 0` : uniquement les films qui ont au moins une note.
- **Score** = note moyenne + 0.01 × nombre de notes.
- `countTopRatedFallback(...)` fournit le `total` pour la pagination.

### 8.5 Films similaires (`findSimilarMovies`)

```cypher
MATCH (source:Movie {id: $movieId})-[:HAS_GENRE]->(g:Genre)<-[:HAS_GENRE]-(m:Movie)
WHERE m.id <> $movieId
WITH m, collect(DISTINCT g.name) AS sharedGenres
OPTIONAL MATCH (r:Rating)-[:FOR_MOVIE]->(m)
WITH m, sharedGenres, avg(r.rating) AS averageRating
RETURN m.id AS id, ...,
       toFloat(size(sharedGenres)) + coalesce(averageRating, 0.0) * 0.25 AS score,
       [g IN sharedGenres | 'Genre commun : ' + g] AS reasons
ORDER BY score DESC, m.title ASC
SKIP $skip LIMIT $limit
```

- Score = nombre de genres communs + 0.25 × note moyenne.
- `countSimilarMovies(movieId)` fournit le `total`.

### 8.6 Pagination

Comme `user-service/WatchListRepository` :

- `SKIP $skip LIMIT $limit` avec `pageable.getOffset()` et `pageable.getPageSize()` bindés ;
- requête `count` séparée pour `totalElements` ;
- `new PageImpl<>(rows, pageable, total)` ;
- `countRecommendations` utilise `CALL { ... UNION ALL ... } RETURN count(DISTINCT movieId)`.

### 8.7 Filtres et sécurité

```java
private String filterClause(String genre, Integer year) {
    StringBuilder clause = new StringBuilder();
    if (genre != null && !genre.isBlank()) {
        clause.append("AND EXISTS { MATCH (m)-[:HAS_GENRE]->(fg:Genre) WHERE toLower(fg.name) = toLower($genre) }");
    }
    if (year != null) {
        clause.append("\nAND m.releaseYear = $year");
    }
    return clause.toString();
}
```

Le filtre genre est insensible à la casse ; toutes les valeurs sont des paramètres bindés.

### 8.8 Mapping des résultats

`mapRow(Record)` construit un `RecommendationRow` à partir des colonnes Cypher (`id`,
`title`, `releaseYear`, `posterUrl`, `genres`, `averageRating`, `score`, `reasons`), avec
gestion des `null` (`releaseYear`, `posterUrl`).

### 8.9 Vérification d'existence

```java
public boolean movieExists(String movieId) {
    return neo4jClient.query("MATCH (m:Movie {id: $movieId}) RETURN count(m) AS count")
        .bind(movieId).to("movieId")
        ...
        .orElse(0L) > 0;
}
```

Permet un 404 propre sur `/similar/{movieId}` si le film n'existe pas.

---

## 9. L'OGM Neo4j (Spring Data Neo4j)

### Entités

```java
@Node("Movie")
@Data @AllArgsConstructor @NoArgsConstructor @Builder
public class Movie {
    @Id private String id;
    private String title;
    private Integer releaseYear;
    private String description;
    private Integer runtimeMinutes;
    private String posterUrl;
    private String backdropUrl;
    @Builder.Default
    @Relationship(type = "HAS_GENRE", direction = Relationship.Direction.OUTGOING)
    private Set<Genre> genres = new HashSet<>();
}
```

- `@Node("Movie")` : mappe la classe sur le label `Movie`.
- `@Relationship(type = "HAS_GENRE", OUTGOING)` : mappe la relation vers les genres.
- `@Id` : identifiant du nœud.
- Même principe pour `Genre` (`@Node("Genre")`) et `Rating` (`@Node("Rating")`, avec
  `@Relationship(type = "FOR_MOVIE", OUTGOING) Movie movie`).

### Repository OGM

```java
public interface MovieNodeRepository extends Neo4jRepository<Movie, String> {
    List<Movie> findByReleaseYear(Integer releaseYear);
}
```

- `Neo4jRepository<Movie, String>` fournit `findById`, `save`, `findAll`, etc.
- `findByReleaseYear` : **derived query** — Spring Data Neo4j génère le Cypher depuis le nom.
- Les requêtes complexes de recommandation passent par `Neo4jClient` (non exprimables par dérivation).

---

## 10. Le service (`RecommendationService`)

```java
@Service
public class RecommendationService {
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final RecommendationRepository recommendationRepository;
    private final RecommendationMapper recommendationMapper;

    public PageResponse<RecommendationItem> getRecommendations(
            String userId, String genre, Integer year, int page, int size) {
        Pageable pageable = toPageable(page, size);
        Page<RecommendationRow> rows =
                recommendationRepository.findRecommendations(userId, genre, year, pageable);
        return PageResponse.from(rows.map(recommendationMapper::toItem));
    }

    public PageResponse<RecommendationItem> getSimilarMovies(
            String movieId, int page, int size) {
        if (!recommendationRepository.movieExists(movieId)) {
            throw new ResourceNotFoundException("Film introuvable : " + movieId);
        }
        Pageable pageable = toPageable(page, size);
        Page<RecommendationRow> rows = recommendationRepository.findSimilarMovies(movieId, pageable);
        return PageResponse.from(rows.map(recommendationMapper::toItem));
    }

    private Pageable toPageable(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE));
    }
}
```

Rôle : construire le `Pageable`, appeler le repository, convertir via `Page.map(...)`,
envelopper dans `PageResponse.from(...)`, lever une 404 si le film n'existe pas.

---

## 11. Le controller (`RecommendationController`)

```java
@RestController
@RequestMapping("/api/recommendation")
@Validated
public class RecommendationController {

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PageResponse<RecommendationItem>> getRecommendations(
            @AuthenticationPrincipal String userId,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(recommendationService.getRecommendations(userId, genre, year, page, size));
    }

    @GetMapping("/similar/{movieId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PageResponse<RecommendationItem>> getSimilarMovies(
            @PathVariable String movieId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(recommendationService.getSimilarMovies(movieId, page, size));
    }
}
```

- `@RestController` = `@Controller` + `@ResponseBody` (sérialisation JSON via Jackson).
- `@Validated` active la validation des `@Min`/`@Max` (`page ≥ 0`, `size` entre 1 et 100) → 400.
- `@AuthenticationPrincipal String userId` récupère l'identité posée par `AuthenticationFilter`.
- `@PreAuthorize("isAuthenticated()")` : double sécurité, route refusée sans authentification.
- `genre` et `year` sont optionnels.

---

## 12. Gestion des erreurs

`GlobalExceptionHandler` (`@RestControllerAdvice`) transforme les exceptions en JSON
`ApiError {code, message}` :

| Exception | HTTP | Code |
| --- | --- | --- |
| `ResourceNotFoundException` | 404 | `NOT_FOUND` |
| `ConstraintViolationException` | 400 | `CONSTRAINT_VIOLATION` |
| `MethodArgumentTypeMismatchException` | 400 | `INVALID_PARAMETER` |
| `MethodArgumentNotValidException` | 400 | map `{champ: message}` |
| `AccessDeniedException` | 403 | `FORBIDDEN` |
| `Exception` | 500 | `INTERNAL_SERVER_ERROR` (log serveur) |

Les 401/403 de sécurité sont produits par `RestAuthenticationEntryPoint` /
`RestAccessDeniedHandler` (JSON `{code, message}`).

---

## 13. Parcours complet d'une requête

```
1. Angular (authGuard vérifie la session)
   → GET https://localhost:4200/api/recommendation?page=0&size=20
     header Authorization: Bearer <JWT>
2. Caddy (HTTPS) → proxy /api/* vers api-gateway:8888
   (retire tout X-User-* entrant)
3. api-gateway
   - vérifie la signature RSA du JWT
   - ajoute X-User-Id = sub, X-User-Role = scope
   - route vers lb://RECOMMENDATION-SERVICE
4. recommendation-service
   - AuthenticationFilter lit X-User-Id / X-User-Role → SecurityContext
   - SecurityConfig : authentifié OK
   - RecommendationController : @PreAuthorize OK, @Min/@Max OK
   - RecommendationService : Pageable → repository → Page.map(mapper) → PageResponse.from
   - RecommendationRepository :
       countRecommendations (content-based ∪ collaborative)
       → si 0 : findTopRatedFallback
       → sinon requête UNION ALL (fusion + tri) avec SKIP/LIMIT
   → 200 JSON { content, page, size, totalElements, totalPages, last }
5. Angular affiche les cartes films, la note moyenne, la raison,
   filtre par genre/année, pagination, bouton « Partager mes recommandations »
```

Exemple de réponse JSON :

```json
{
  "content": [
    {
      "id": "m-123",
      "title": "Interstellar",
      "releaseYear": 2014,
      "posterUrl": "https://...",
      "genres": ["Science-fiction", "Drame"],
      "averageRating": 4.5,
      "score": 5.775,
      "reasons": [
        "Genres similaires : Science-fiction",
        "Les utilisateurs qui partagent vos goûts ont aimé ce film"
      ]
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 12,
  "totalPages": 1,
  "last": true
}
```

---

## 14. Concepts de Cypher utilisés

| Cypher | Signification |
| --- | --- |
| `(n:Label)` | Nœud de label `Label` |
| `-[:REL]->` / `<-[:REL]-` | Relation sortante / entrante |
| `MATCH ... WHERE ...` | Chercher des motifs, filtrer |
| `WITH ...` | Étape intermédiaire de variables |
| `RETURN ... AS ...` | Colonnes renvoyées |
| `collect(x)` | Regrouper en liste |
| `count`, `avg`, `sum` | Agrégations |
| `NOT EXISTS { ... }` | Vérifier qu'un motif n'existe pas |
| `OPTIONAL MATCH` | Comme un LEFT JOIN |
| `coalesce(x, 0.0)` | Valeur par défaut si null |
| `[(m)-[:REL]->(x) \| x.prop]` | Compréhension de liste |
| `CALL { ... UNION ALL ... }` | Réunir deux sous-requêtes |
| `$param` | Paramètre bindé (jamais concaténé) |
| `SKIP $skip LIMIT $limit` | Pagination |

---

## 15. Concepts à retenir pour l'audit

| Critère d'audit | Réponse dans le code |
| --- | --- |
| Spring Data Neo4j employé ? | `spring-boot-starter-data-neo4j`, `Neo4jClient` + `Neo4jRepository`. |
| OGM Neo4j pour mapper objets → nœuds/relations ? | `@Node`, `@Relationship`, `MovieNodeRepository extends Neo4jRepository`. |
| Algorithme de recommandation (content-based, collaborative…) ? | Les deux en Cypher, scores pondérés, fusion et fallback. |
| Compréhension de Cypher ? | Traversées, `collect`, `count`, `avg`, `sum`, `NOT EXISTS`, `OPTIONAL MATCH`, `WITH`, `UNION ALL`, paramètres bindés. |
| Recommandations basées sur notes et films liés ? | `GAVE_RATING` → films aimés → genres communs + voisins. |
| Filtres genre / année ? | Paramètres optionnels injectés dans les requêtes. |
| Partage ? | Bouton « Partager mes recommandations » côté Angular. |
| Sécurité ? | Identité issue du JWT via le gateway, `@PreAuthorize`, validation des paramètres, erreurs JSON. |
| Architecture microservices ? | Service autonome, Eureka, gateway, Docker, aucun port exposé. |

---

## 16. Tester / démontrer à l'auditeur

### Interface

1. Se connecter.
2. Cliquer sur **Recommandations** dans la sidebar (route `/recommandations`, `authGuard`).
3. La page charge les recommandations personnalisées.
4. Filtrer par genre / année, paginer, cliquer **Partager mes recommandations**.

### curl (via le gateway)

```bash
# 1. Se connecter pour obtenir l'access token
curl -s http://localhost:8888/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"identifier":"demo1@neo4flix.com","password":"Demo@123456789"}'

# 2. Appeler les recommandations
curl -s "http://localhost:8888/api/recommendation?genre=Drame&year=2020&page=0&size=10" \
  -H "Authorization: Bearer <accessToken>"

# 3. Films similaires
curl -s "http://localhost:8888/api/recommendation/similar/<movieId>" \
  -H "Authorization: Bearer <accessToken>"

# 4. Sans token → 401
curl -i http://localhost:8888/api/recommendation

# 5. Paramètre invalide → 400
curl -i "http://localhost:8888/api/recommendation?page=-1" -H "Authorization: Bearer <accessToken>"
```

### Neo4j Browser

```cypher
// Voir le graphe autour d'un utilisateur
MATCH (u:User {id: '<userId>'})-[:GAVE_RATING]->(r:Rating)-[:FOR_MOVIE]->(m:Movie)-[:HAS_GENRE]->(g:Genre)
RETURN u, r, m, g LIMIT 50

// Vérifier les films aimés (base des recommandations)
MATCH (u:User {id: '<userId>'})-[:GAVE_RATING]->(r:Rating)-[:FOR_MOVIE]->(m:Movie)
WHERE r.rating >= 4
RETURN m.title, r.rating
```

---

## 17. Limites connues

1. **Seuil « film aimé » fixé à 4** : un film noté 3 n'entre pas dans le profil (choix à documenter).
2. **Pas de normalisation de popularité** : un film très noté peut dominer le fallback.
3. **Pas de cache** : chaque appel recalcule.
4. **Similarité uniquement par genres** : on pourrait ajouter acteurs/réalisateur (relation `ACTED_IN` déjà présente).
5. **Pagination en Cypher** (`SKIP`/`LIMIT` + `count` séparé) : correcte, mais la requête `UNION ALL`
   recalculera les deux branches à chaque page ; un cache ou une matérialisation serait utile à grande échelle.

---

## 18. Lancer / compiler

```bash
cd backend/recommendation-service
./mvnw -DskipTests compile
```

Depuis la racine du dépôt, générez les clés RSA puis démarrez la stack :

```bash
make start
make app
```

Pour le mode backend seul, utilisez `make start` puis `make backend-dev`.
Healthcheck : `GET /actuator/health`.
