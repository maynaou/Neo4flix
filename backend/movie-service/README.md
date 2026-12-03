# Movie Service — première étape

Le service expose uniquement `GET /api/movies` sur le port `8082`.
Il retourne une liste de films triée par titre, avec `id`, `title`, `releaseYear`,
`genres` et `actors`. Ce GET est public ; les autres requêtes sont refusées.

## Démarrer et remplir Neo4j

Depuis la racine du projet, démarrer la base existante :

```bash
docker compose -f backend/docker-compose.yml up -d neo4j
```

Ajoutez `TMDB_API_KEY` (clé API v3) ou `TMDB_READ_ACCESS_TOKEN` (jeton Bearer)
dans `backend/movie-service/.env`. Ce fichier est ignoré par Git et Spring le
charge au démarrage depuis le dossier `movie-service`. Puis :

```bash
cd backend/movie-service
set -a
source ../.env
source .env
set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev -Dmaven.test.skip=true
```

Le profil `dev` importe les 20 films populaires de TMDB et leurs détails dans
Neo4j. Le chargement est désactivé sans ce profil.

`TmdbMovieSeeder` récupère les films depuis TMDB et les enregistre avec
`Neo4jClient` :

- `MERGE (movie:Movie {id: movieData.id})` retrouve le film ou le crée.
- `FOREACH` enregistre les genres et acteurs de chaque film.
- `MERGE` évite de dupliquer les films, nœuds et relations lors d'un nouvel import.

L'import est additif : il ne supprime pas les films ou les utilisateurs déjà
présents dans la base. Pour charger plutôt le catalogue local de démonstration,
utilisez le profil `demo` au lieu du profil `dev`; ses identifiants commencent
par `demo-`.

Le graphe utilise `(Movie)-[:HAS_GENRE]->(Genre)` et
`(Actor)-[:ACTED_IN]->(Movie)`. Le constructeur Lombok conserve des listes
vides par défaut grâce à `@Builder.Default`.

Dans `MovieService.getAll()`, `findAll(sort)` lit le catalogue, `stream()`
permet de parcourir la liste, `map(this::toResponse)` transforme les entités
en DTO, et `toList()` construit le tableau retourné par le contrôleur.

## Vérifier le GET

Dans un deuxième terminal :

```bash
curl -i http://localhost:8082/api/movies
```

Pour voir les relations dans Neo4j Browser (`http://localhost:7474`) :

```cypher
MATCH (movie:Movie)
OPTIONAL MATCH (movie)-[genreRelation:HAS_GENRE]->(genre:Genre)
OPTIONAL MATCH (actor:Actor)-[actorRelation:ACTED_IN]->(movie)
RETURN movie, genreRelation, genre, actorRelation, actor
```

Les prochaines étapes du backend sont : détail d'un film, création,
modification, suppression, recherche, pagination, informations complètes,
JWT et autorisations, moyenne des notes via Rating, puis Docker.
La recommandation restera dans le futur Recommendation Service.
