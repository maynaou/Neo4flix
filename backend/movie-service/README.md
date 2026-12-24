# Movie Service — première étape

Le service expose `GET /api/movies` et `POST /api/movies` sur le port `8082`.
Le GET retourne les films triés par titre. Le POST crée un film et répond avec
`201 Created`. Ces deux routes sont publiques ; les autres requêtes sont refusées.

Exemple de création :

```bash
curl -i -X POST http://localhost:8082/api/movies \
  -H 'Content-Type: application/json' \
  -d '{
    "title": "Film exemple",
    "releaseYear": 2025,
    "description": "Résumé du film",
    "runtimeMinutes": 120,
    "posterUrl": "https://example.com/poster.jpg",
    "backdropUrl": "https://example.com/backdrop.jpg",
    "genres": ["Drame", "Science-fiction"],
    "actors": ["Acteur exemple"]
  }'
```

Le titre est obligatoire. Les autres champs sont optionnels ; `genres` et
`actors` sont des listes de noms, et peuvent être omis.

Après la sauvegarde d'un film, `movie-service` publie un événement `CREATED`
contenant son `movieId` sur Kafka (`movieTopic`). `media-service` consomme cet
événement et enregistre le `movieId` dans un nœud Neo4j `MovieReference`.

## Démarrer et remplir Neo4j

Depuis la racine du projet, démarrer la base existante :

```bash
docker compose up -d neo4j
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

Le profil `dev` importe jusqu'à 100 films TMDB et leurs détails dans
Neo4j. Le chargement est désactivé sans ce profil.

`TmdbMovieSeeder` récupère les films depuis TMDB et les enregistre avec
`Neo4jClient` :

- Le `tmdbId` sert à retrouver le même film TMDB lors d'un nouvel import.
- Un UUID est généré par Neo4j à la création ; l'annotation
  `@GeneratedValue` de l'entité s'applique, elle, aux sauvegardes via Spring Data.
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

Les prochaines étapes du backend sont : détail d'un film, modification,
suppression, recherche, pagination, informations complètes,
JWT et autorisations, moyenne des notes via Rating, puis Docker.
Les recommandations personnalisées sont gérées par le Recommendation Service
(`backend/recommendation-service`) à partir des notes et des genres présents
dans Neo4j.
