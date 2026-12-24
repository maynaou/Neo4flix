# Neo4j dans Neo4flix

Neo4flix utilise Neo4j comme base orientée graphe. Les données ne sont pas
uniquement regroupées dans des tableaux : chaque utilisateur, film, acteur ou
genre devient un nœud relié à d'autres nœuds par une relation.

```mermaid
flowchart LR
    U[(User)] -->|WATCHLIST addedAt| M[(Movie)]
    A[(Actor)] -->|ACTED_IN| M
    M -->|HAS_GENRE| G[(Genre)]
    R[(Rating)] -->|FOR_MOVIE| M
    U -. identifiant utilisateur .-> R
```

## Modèle principal

| Élément | Propriétés ou relations |
|---|---|
| `User` | `id`, `username`, `email`, `password`, `role`, `twoFactorEnabled`, `twoFactorSecret` |
| `Movie` | `id`, `tmdbId`, `title`, `releaseYear`, `description`, `posterUrl`, `backdropUrl` |
| `Actor` | `name` |
| `Genre` | `name` |
| `Rating` | `id`, `userId`, `movieId`, `rating`, dates |
| `RefreshToken` | `tokenHash`, `expiryDate`, `userId` |

Relations principales :

```text
(User)-[:WATCHLIST {addedAt: datetime}]->(Movie)
(Actor)-[:ACTED_IN]->(Movie)
(Movie)-[:HAS_GENRE]->(Genre)
(Rating)-[:FOR_MOVIE]->(Movie)
```

## Watchlist

[WatchListService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/WatchListService.java)
charge et modifie la watchlist.
[WatchListRepository.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/repository/WatchListRepository.java)
contient notamment les requêtes Cypher suivantes :

```cypher
MATCH (user:User {id: $userId})
MATCH (movie:Movie {id: $movieId})
MERGE (user)-[relation:WATCHLIST]->(movie)
ON CREATE SET relation.addedAt = datetime()
RETURN movie
```

Cette relation porte une date `addedAt`. Elle permet de connaître quand un film
a été ajouté, sans créer une copie complète du film pour chaque utilisateur.

## Import des films

[MovieImporter.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/MovieImporter.java)
utilise cette stratégie :

```cypher
UNWIND $movies AS movieData
MERGE (movie:Movie {tmdbId: movieData.tmdbId})
FOREACH (genreName IN movieData.genres |
    MERGE (genre:Genre {name: genreName})
    MERGE (movie)-[:HAS_GENRE]->(genre)
)
```

`MERGE` évite les doublons. `UNWIND` transforme une liste Java de films en
plusieurs lignes Cypher. `FOREACH` parcourt les genres et les acteurs.

## Contraintes d'identité

[UserIdentityConstraintInitializer.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/schema/UserIdentityConstraintInitializer.java)
crée des contraintes au démarrage :

```cypher
CREATE CONSTRAINT user_id_unique IF NOT EXISTS
FOR (user:User) REQUIRE user.id IS UNIQUE

CREATE CONSTRAINT user_username_unique IF NOT EXISTS
FOR (user:User) REQUIRE user.username IS UNIQUE

CREATE CONSTRAINT user_email_unique IF NOT EXISTS
FOR (user:User) REQUIRE user.email IS UNIQUE
```

L'initialiseur vérifie aussi les doublons avant de créer les contraintes. Cela
évite qu'un démarrage échoue silencieusement avec des données déjà incohérentes.

## Notes

[RatingService.java](/home/abaid/Neo4flix/backend/rating-service/src/main/java/com/example/rating_service/service/RatingService.java)
interroge les notes du film pour calculer une moyenne :

```java
List<Integer> ratings = ratingRepository.findAllRatingsByMovieId(movieId);
```

Le service est responsable du calcul Java, tandis que le repository reste
responsable du stockage et des requêtes Neo4j.

## Explorer les données

Après avoir démarré Neo4j, l'interface est disponible sur `http://localhost:7474`.

Exemples Cypher :

```cypher
// Visualiser le catalogue et ses genres
MATCH (movie:Movie)-[:HAS_GENRE]->(genre:Genre)
RETURN movie, genre
LIMIT 100
```

```cypher
// Films dans une watchlist utilisateur
MATCH (user:User)-[w:WATCHLIST]->(movie:Movie)
RETURN user.username, movie.title, w.addedAt
```

```cypher
// Genres associés à un acteur
MATCH (actor:Actor)-[:ACTED_IN]->(movie:Movie)-[:HAS_GENRE]->(genre:Genre)
WHERE actor.name = "Tom Cruise"
RETURN DISTINCT genre.name
```