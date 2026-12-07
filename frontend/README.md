# Neo4flix — frontend Angular

Interface française responsive : catalogue, recherche, genres, fiches de films,
watchlist, inscription et connexion. L'identité utilise Cotton `#EDEBDD`,
Cherry Red `#810100`, Maroon `#630000` et Noir Black `#1B1717`, avec Inter
pour les textes et Space Grotesk pour les titres.

## Lancer le frontend

Node.js 22.22.3 minimum dans la branche 22 est requis par Angular 22.

Le catalogue et les fiches de films utilisent l'API Neo4flix. Démarrer la
passerelle backend sur `http://localhost:8888` avant d'utiliser les
fonctionnalités connectées. L'URL de développement est définie dans
`src/environments/environment.development.ts`.

```bash
cd frontend
npm ci
npm start
```

Ouvrir `http://localhost:4200`. Les requêtes Angular sont envoyées directement
à `http://localhost:8888`; aucun proxy Angular n'est utilisé en développement.
Le backend reste responsable de ses sources externes et de son seeding.

L'origine frontend `http://localhost:4200` doit être autorisée par le CORS de
l'API Gateway.

## Organisation du code

```text
src/app/
  core/
    api.config.ts       # Endpoints REST du backend et timeout HTTP
    data/               # Normalisation des films reçus du backend
    interceptors/       # Traitement transversal des requêtes HTTP
    models/             # Contrats TypeScript : films et authentification
    services/           # Catalogue, session, watchlist et notifications
  features/
    auth/               # Connexion et inscription
    catalog/            # Exploration, genres et filtrage
    movies/             # Fiche d'un film
  shared/               # Icônes et cartes réutilisables
  app.component.ts      # Logique de la navigation principale
  app.component.html    # Template de la navigation principale
  app.routes.ts         # Routes et chargement des pages
```

Chaque grande page sépare son TypeScript de son template HTML. Les modèles
décrivent les données, les services gèrent les appels et l'état, et les pages
coordonnent l'affichage. Le filtrage du catalogue est une fonction pure dans
`features/catalog/catalog.filters.ts`. Les URLs d'API et le timeout sont
définis dans `core/api.config.ts`.

Prettier assure un formatage cohérent :

```bash
npm run format
npm run format:check
```

## Fonctionnement

- `CatalogService` utilise `GET /api/movie/search` avec les paramètres
  backend `title`, `genre`, `year`, `page` et `size`. La recherche est différée
  de 280 ms et les requêtes précédentes sont annulées quand les filtres changent.
  Les pages backend commencent à zéro ; l'interface les affiche à partir de un.
  Les affiches, titres, années et genres viennent du DTO `MovieSummary`.
  En cas d'erreur, l'interface affiche un message et un bouton pour réessayer ;
  aucun faux catalogue n'est substitué à la réponse de l'API.
- Les fiches `/films/:id` chargent leurs détails depuis
  `GET /api/movie/{id}` (`MovieResponse`), dont le résumé, la durée, les visuels
  et les acteurs. Le backend ne fournit pas d'endpoint de recommandations ;
  le frontend ne génère donc pas de films similaires.
- `CatalogService` expose aussi `getMovies(page, size)`,
  `createMovie(request)`, `updateMovie(id, request)` et `deleteMovie(id)` pour
  les routes CRUD existantes (`GET/POST /api/movie`, `PUT/DELETE /api/movie/{id}`).
  Le bouton et le formulaire d'ajout apparaissent après connexion à un compte
  portant `ROLE_ADMIN` dans le claim JWT `scope`. Le backend reste l'autorité
  pour autoriser ou refuser la création; aucune interface de modification ou
  suppression n'est ajoutée.
- La page `/genres` organise les genres disponibles dans une grille bento.
  Chaque carte ouvre `/genres/<slug>` : le genre reste fixé sur cette page,
  avec les filtres d'année et de tri. Les liens fonctionnent aussi en accès
  direct, dans un nouvel onglet et avec le retour du navigateur.
  Les 19 visuels éditoriaux sont servis depuis `public/assets/genres`. Le fichier
  `sources.json` conserve les métadonnées de provenance, sans credentials.
  Le dégradé de marque reste au-dessus de l'image. GSAP anime le survol
  et un volet illustré entre la carte et sa page. Le mouvement réduit
  supprime cette animation et les effets ne se déclenchent pas sur un appui tactile.
- Les filtres de titre, genre et année sont envoyés au backend. Le backend
  n'expose pas de paramètre de tri : les options de tri autres que son ordre
  fixe ne peuvent pas être appliquées sans faire évoluer son contrat.
- Les lectures du catalogue transitent par l'API Gateway (`:8888`) afin que
  l'en-tête JWT soit validé et relayé au service film. Le gateway exige une
  authentification pour toutes ses routes protégées ; l'accès anonyme au
  catalogue n'est pas disponible dans le contrat backend actuel.
- Les polices et les visuels décoratifs de la page d'authentification restent
  dans `public/assets`. Un film sans affiche reçoit un visuel typographique.
- `AuthService` utilise les routes existantes : `POST /api/auth/register`,
  `POST /api/auth/login`, `POST /api/auth/refresh/{token}` et
  `POST /api/auth/logout` (avec `{ "refreshToken": "..." }`). Le logout invalide
  le refresh token côté backend et efface la session frontend. Le JWT d'accès
  reste valide jusqu'à son expiration (5 minutes). Le backend ne fournit pas
  encore d'endpoint de profil utilisateur ; l'interface affiche donc un état
  de compte générique.
- La watchlist est stockée dans `localStorage`, par utilisateur ou invité,
  sur cet appareil uniquement. Elle n'est pas synchronisée avec Neo4j.
  Un cache des réponses backend conserve les films enregistrés et les
  150 derniers films consultés, pour retrouver la liste après un rechargement.
- Le partage d'une fiche utilise le partage natif du navigateur, ou copie
  son lien. Les routes `/films/:id` peuvent être ouvertes directement.
- Les notes, moyennes et recommandations personnalisées restent à raccorder
  quand leurs endpoints seront disponibles.

`Ctrl+K` / `⌘+K` ouvre le champ de recherche. La navigation est utilisable au
clavier et les effets respectent `prefers-reduced-motion`. Aucun script de test
frontend n'est configuré dans `package.json`.

## Animations GSAP

Le bouton à côté du logo replie la barre latérale en une colonne d'icônes de
80 px, ou la rouvre. Le mode ouvert utilise des groupes de liens alignés et un
pied de navigation simplifié. Les liens gardent leurs noms accessibles et
leurs infobulles en mode compact ; le choix est mémorisé sur cet appareil.
`SidebarMotionDirective` utilise une timeline GSAP pour synchroniser la largeur,
le fondu des libellés et la rotation du chevron. Le bouton reste au même endroit
dans les deux modes, et les icônes gardent leur taille réelle. Un clic pendant
la transition repart de sa position courante. Les positions de ScrollTrigger
sont recalculées à la fin du mouvement. Le mouvement réduit est respecté et
la navigation mobile garde sa barre basse.

Les directives de `src/app/shared/motion.directives.ts` ajoutent les mouvements
aux pages existantes, sans changer les appels aux API :

- `nfxPageMotion` anime le fondu d'entrée des pages en 0,4 seconde. Sa clé
  relance le fondu quand une route réutilise le même composant.
- `nfxReveal` fait apparaître les titres, sections et affiches quand ils
  atteignent 93 % de la hauteur de l'écran. Le déplacement est de 24 px sur
  ordinateur et 14 px sur mobile, avec un petit décalage entre les affiches.
- `nfxHeroMotion` anime le changement de film à la une et ajoute une légère
  parallaxe au visuel sur ordinateur. `ScrollTrigger` lie sa position au
  défilement natif ; aucun défilement personnalisé n'est imposé.

`gsap.matchMedia()` désactive les animations JavaScript lorsque l'utilisateur
demande un mouvement réduit. Les éléments restent visibles avant leur
apparition animée ; le focus clavier ou un clic termine immédiatement l'effet.
`media.revert()` nettoie les animations et les déclencheurs quand une directive
disparaît. Les positions de scroll sont recalculées après les changements de
catalogue, de filtres ou de disposition.

## Compiler

```bash
npm run build
```

Le résultat se trouve dans `dist/neo4flix/browser`.

## Conteneur frontend

```bash
docker build -t neo4flix-ui .
docker run --rm --env-file .env.local -p 4200:80 --add-host=host.docker.internal:host-gateway neo4flix-ui
```

Nginx sert Angular et transmet les API aux services existants. Utiliser
`-e MOVIE_API_URL=http://api-gateway:8888` et
`-e USER_API_URL=http://user-service:8080` si les conteneurs partagent un réseau.
Le build de production utilise une base d'API relative et les routes Nginx
ci-dessus ; seule la configuration de développement utilise l'URL directe.
Éviter de copier les ports locaux de `.env.example` dans l'environnement
Docker : utiliser les valeurs `host.docker.internal` ci-dessus ou les noms des
services sur le réseau Docker.
Cette configuration n'ajoute pas HTTPS : le certificat et la terminaison TLS
appartiennent au déploiement de l'application.
