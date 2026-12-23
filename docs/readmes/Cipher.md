# Cypher, cryptographie et chiffrement

Ce document distingue deux concepts souvent confondus :

- **Cypher** est le langage de requêtes utilisé pour lire et modifier le graphe Neo4j.
- La **cryptographie** protège les mots de passe, les JWT, les refresh tokens et les données transportées.

## Le langage Cypher

Cypher est un langage déclaratif. Il décrit les motifs de nœuds et de relations
que Neo4j doit trouver ou créer. Les variables restent accessibles après avoir
traversé le motif.

```cypher
MATCH (user:User)-[:WATCHLIST]->(movie:Movie)
WHERE user.username = "admin"
RETURN movie.title
```

| Élément Cypher | Signification |
|---|---|
| `(user:User)` | Nœud portant le label `User`, accessible via `user` |
| `(movie:Movie)` | Nœud portant le label `Movie` |
| `-[:WATCHLIST]->` | Relation orientée nommée `WATCHLIST` |
| `{id: $userId}` | Propriété égale au paramètre Java `$userId` |
| `MATCH` | Recherche un motif déjà présent |
| `MERGE` | Crée le motif seulement s'il n'existe pas |
| `WHERE` | Filtre les résultats |
| `WITH` | Transmet un résultat intermédiaire |
| `RETURN` | Définit les colonnes retournées |
| `SET` | Modifie des propriétés |
| `DELETE` | Supprime un nœud ou une relation |
| `DETACH DELETE` | Supprime un nœud avec toutes ses relations |

## Paramètres Cypher depuis Java

Neo4flix n'insère pas directement les valeurs dans les chaînes Cypher. Les
requêtes utilisent des paramètres afin d'éviter les injections Cypher :

```java
neo4jClient.query("""
        MATCH (user:User {id: $userId}), (movie:Movie {id: $movieId})
        MERGE (user)-[watchlist:WATCHLIST]->(movie)
        ON CREATE SET watchlist.addedAt = datetime()
        RETURN movie.id AS id
        """)
        .bind(userId).to("userId")
        .bind(movieId).to("movieId")
        .fetch()
        .one();
```

Ce code se trouve dans
[WatchListRepository.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/repository/WatchListRepository.java).

Les paramètres isolent l'identifiant utilisateur fourni par le JWT des règles
déclaratives de la requête.

## Ajouter ou retirer un film de la watchlist

Un utilisateur peut être relié à un film avec une relation portant une date :

```cypher
MATCH (user:User {id: $userId}), (movie:Movie {id: $movieId})
MERGE (user)-[watchlist:WATCHLIST]->(movie)
ON CREATE SET watchlist.addedAt = datetime()
RETURN movie.id AS id
```

Pour retirer le film :

```cypher
MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie {id: $movieId})
DELETE watchlist
```

`MERGE` évite qu'un second appel crée une relation `WATCHLIST` supplémentaire.
Le même film reste lié une seule fois avec la même relation.

## Lire une page de watchlist

[WatchListRepository.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/repository/WatchListRepository.java)
agrège les genres avant de retourner une page :

```cypher
MATCH (user:User {id: $userId})-[watchlist:WATCHLIST]->(movie:Movie)
OPTIONAL MATCH (movie)-[:HAS_GENRE]->(genre:Genre)
WITH movie, watchlist, collect(DISTINCT genre.name) AS genres
ORDER BY watchlist.addedAt DESC, movie.id ASC
RETURN movie.id AS id,
       movie.title AS title,
       genres AS genres
SKIP $skip
LIMIT $limit
```

La lecture suit le chemin suivant :

```text
Utilisateur
  -> relation WATCHLIST
  -> Film
  -> relation HAS_GENRE
  -> Genre
```

Le frontend reçoit ensuite les films sous forme de `WatchListResponse`, sans
avoir à écrire directement Cypher.

## Créer ou modifier une note

[RatingRepository.java](/home/abaid/Neo4flix/backend/rating-service/src/main/java/com/example/rating_service/repository/RatingRepository.java)
utilise cette requête pour créer ou mettre à jour une note :

```cypher
MATCH (u:User {id: $userId}), (m:Movie {id: $movieId})
MERGE (r:Rating {userId: $userId, movieId: $movieId})
ON CREATE SET r.id = randomUUID(), r.createdAt = datetime()
SET r.rating = $rating, r.updatedAt = datetime()
MERGE (u)-[:GAVE_RATING]->(r)
MERGE (r)-[:FOR_MOVIE]->(m)
```

La moyenne peut être calculée avec une agrégation Cypher :

```cypher
MATCH (r:Rating)-[:FOR_MOVIE]->(m:Movie {id: $movieId})
RETURN coalesce(avg(toFloat(r.rating)), 0.0) AS averageRating,
       count(r.rating) AS ratingCount
```

Dans le projet, une requête récupère les valeurs individuelles puis
`RatingService` calcule également leur moyenne. Ce point montre qu'une règle
peut être exécutée soit côté Java, soit directement dans Cypher selon le besoin.

## Rechercher des films

[MovieSearchRepository.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/repository/MovieSearchRepository.java)
construit dynamiquement des conditions Cypher pour rechercher :

```cypher
MATCH (m:Movie)
WHERE toLower(m.title) CONTAINS $title
  AND m.releaseYear = $year
RETURN m
SKIP $skip
LIMIT $limit
```

Pour filtrer un genre, le code utilise un motif relationnel :

```cypher
EXISTS {
    MATCH (m)-[:HAS_GENRE]->(g:Genre)
    WHERE toLower(g.name) = $genre
}
```

Les conditions sont assemblées côté Java, puis `Neo4jClient` fournit les valeurs
dans `bindAll(params)`. Les paramètres évitent les interpolations dangereuses,
tandis que les conditions changent selon les filtres réellement présents.

## Importer les données TMDB

[MovieImporter.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/MovieImporter.java)
utilise `UNWIND` pour parcourir une liste de films reçue depuis Java :

```cypher
UNWIND $movies AS movieData
MERGE (movie:Movie {tmdbId: movieData.tmdbId})
ON CREATE SET movie.id = randomUUID(),
              movie.version = 0
SET movie.title = movieData.title,
    movie.description = movieData.description
FOREACH (genreName IN movieData.genres |
    MERGE (genre:Genre {name: genreName})
    MERGE (movie)-[:HAS_GENRE]->(genre)
)
```

`UNWIND` transforme chaque objet de la liste en une ligne Cypher. `MERGE`
identifie le film par son `tmdbId`, puis `FOREACH` crée les genres et les
relations `HAS_GENRE` associés.

## Contraintes et index

[Neo4jSchemaInitializer.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/Neo4jSchemaInitializer.java)
crée les contraintes suivantes :

```cypher
CREATE CONSTRAINT movie_id_unique IF NOT EXISTS
FOR (m:Movie) REQUIRE m.id IS UNIQUE

CREATE CONSTRAINT movie_tmdb_id_unique IF NOT EXISTS
FOR (m:Movie) REQUIRE m.tmdbId IS UNIQUE

CREATE INDEX movie_release_year IF NOT EXISTS
FOR (m:Movie) ON (m.releaseYear)
```

Les contraintes empêchent les doublons d'identifiants. Les index accélèrent
les recherches sur les propriétés fréquemment utilisées.

## Protéger les mots de passe

Spring `PasswordEncoder` transforme le mot de passe lors de l'inscription :

```java
authRegister.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
```

Il est ensuite vérifié avec `matches(...)`. Un mot de passe encodé est une dérivation
cryptographique, pas un chiffrement réversible : la base ne doit pas conserver
la chaîne saisie telle quelle.

## Clés RSA

[SecurityConfig.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/config/SecurityConfig.java)
charge une clé privée et une clé publique depuis `src/main/resources/certs`.

Le user service utilise la clé privée pour encoder les JWT :

```java
JwtEncoder jwtEncoder()
```

Le gateway et les services utilisent la clé publique pour vérifier les signatures.

```mermaid
flowchart LR
    U[User Service] -->|clé privée RSA| J[JWT signé]
    J -->|signature| G[API Gateway]
    G -->|clé publique RSA| V[Signature valide]
    V --> P[Accès autorisé]
```

La clé privée ne doit jamais être envoyée au frontend ou à Git. Dans une véritable
production, elle devrait être gérée par un coffre-fort ou des secrets d'orchestrateur.

## Structure JWT

Le JWT contient :

- `sub` : identifiant utilisateur
- `scope` : rôles séparés par des espaces
- `iat` : date de création
- `exp` : date d'expiration
- `iss` : `security-service`

Un JWT est signé pour empêcher sa modification, mais son contenu reste lisible.
L'objectif n'est donc pas de placer dedans un mot de passe ou une autre donnée secrète.

## Refresh token

Le refresh token brut est un secret de session de 32 octets aléatoires.
Neo4j ne reçoit que son SHA-256 :

```java
byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
return HexFormat.of().formatHex(hashed);
```

Cette approche permet au backend de rechercher le token tout en évitant de stocker
sa valeur directement.

## TOTP

La 2FA utilise HMAC-SHA1 avec un secret partagé, un compteur de 30 secondes et
six chiffres. Elle n'est pas liée au chiffrement RSA :

| Donnée | Rôle |
|---|---|
| Secret TOTP | Génère les codes temporaires |
| Secret RSA privé | Signe les JWT |
| Clé publique RSA | Vérifie les JWT |
| Refresh token brut | Renouvelle la session |
| Hash SHA-256 | Référence le refresh token sans le conserver en clair |

## HTTPS

Caddy ajoute une couche de transport TLS avec `tls internal` en local. Elle
chiffre les données entre le navigateur et Caddy. Les communications entre
conteneurs Docker restent dans le réseau Compose dans cet exercice.