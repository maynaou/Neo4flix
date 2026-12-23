# TMDB

TMDB fournit les métadonnées de démonstration utilisées pour remplir automatiquement
Neo4j. L'import est ajouté dans le profil Spring `dev` et ne doit pas être confondu
avec une API de recommandation exécutée au moment des requêtes du frontend.

```mermaid
flowchart LR
    T[TMDB REST API] -->|Découverte et détails| S[TmdbMovieSeeder]
    S -->|Listes normalisées| I[MovieImporter]
    I -->|MERGE / Cypher| N[(Neo4j)]
    N -->|GET /api/movie| G[API Gateway]
    G -->|Catalogue Angular| F[Frontend]
```

## Emplacements dans le code

- [TmdbMovieSeeder.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/TmdbMovieSeeder.java)
  appelle TMDB.
- [TmdbKeysConfig.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/config/TmdbKeysConfig.java)
  charge les variables `TMDB_API_KEY` et `TMDB_READ_ACCESS_TOKEN`.
- [MovieImporter.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/MovieImporter.java)
  transforme les données reçues en nœuds Neo4j.
- [MovieSnapshotExporter.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/MovieSnapshotExporter.java)
  produit un export pour permettre un chargement reproductible.
- [MovieSnapshotLoader.java](/home/abaid/Neo4flix/backend/movie-service/src/main/java/com/example/movie_service/seed/MovieSnapshotLoader.java)
  restaure les données locales dans le profil approprié.

## Configuration

Le backend charge les propriétés depuis les variables d'environnement :

```properties
tmdb.read-access-token=${TMDB_READ_ACCESS_TOKEN}
tmdb.api-key=${TMDB_API_KEY}
```

Dans Docker Compose, elles proviennent du fichier racine `.env` :

```text
TMDB_API_KEY=
TMDB_READ_ACCESS_TOKEN=
```

Un jeton Bearer est recommandé pour cet import. Ne placez jamais votre clé dans
du code HTML, Angular ou un dépôt Git.

## Découverte des films

Le seeder demande cinq pages de films populaires triés par nombre de votes :

```java
JsonNode results = get(tmdb,
    "/discover/movie?language=fr-FR&sort_by=vote_count.desc&page={page}",
    page)
    .path("results");
```

Pour chaque identifiant trouvé, il appelle les détails avec les crédits :

```java
JsonNode details = get(tmdb,
    "/movie/{id}?language=fr-FR&append_to_response=credits",
    id);
```

Cela permet d'obtenir le résumé, la durée, les genres, les acteurs, l'affiche
et l'image d'arrière-plan.

## Normalisation

```java
movie.put("tmdbId", tmdbId);
movie.put("title", title);
movie.put("releaseYear", year(text(d.path("release_date"))));
movie.put("posterUrl", imageUrl(d.path("poster_path"), "w500"));
movie.put("backdropUrl", imageUrl(d.path("backdrop_path"), "w1280"));
movie.put("genres", names(d.path("genres"), Integer.MAX_VALUE));
movie.put("actors", names(d.path("credits").path("cast"), 12));
```

Les films sans titre sont ignorés. Les URLs d'images sont construites à partir
de `https://image.tmdb.org/t/p/`.

## Import dans Neo4j

Le seeder ne crée pas directement les nœuds. Il transmet une liste à
`MovieImporter`, qui exécute :

```cypher
UNWIND $movies AS movieData
MERGE (movie:Movie {tmdbId: movieData.tmdbId})
ON CREATE SET movie.id = randomUUID(),
              movie.version = 0
SET movie.title = movieData.title,
    movie.description = movieData.description
```

`tmdbId` sert d'identifiant stable auprès de TMDB. `id` est l'identifiant interne
utilisé par les API Neo4jflix.

## Quand l'import est exécuté

Dans `TmdbMovieSeeder`, l'import est ignoré si :

- le catalogue contient déjà au moins un film
- `TMDB_READ_ACCESS_TOKEN` est absent
- TMDB répond avec une erreur

Le profil Spring est `dev`. Sans ce profil, l'application n'appelle pas TMDB
automatiquement.