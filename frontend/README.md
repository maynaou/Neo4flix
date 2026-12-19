# Neo4flix — frontend Angular

Interface française responsive : catalogue, recherche, genres, fiches de films,
watchlist, inscription et connexion. L'identité utilise Cotton `#EDEBDD`,
Cherry Red `#810100`, Maroon `#630000` et Noir Black `#1B1717`, avec Inter
pour les textes et Space Grotesk pour les titres.

[Guide détaillé pour comprendre le frontend](GUIDE.md)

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
    services/           # Accès aux films, recherche, session et watchlist
  features/
    auth/               # Connexion et inscription
    catalog/            # Exploration, genres et filtrage de « Ma liste »
      movie-admin/      # Formulaires d’ajout, de modification et de suppression
    movies/             # Fiche d'un film
  shared/               # Icônes et cartes réutilisables
  app.component.ts      # Logique de la navigation principale
  app.component.html    # Template de la navigation principale
  app.routes.ts         # Routes et chargement des pages
```

Pour suivre un parcours, commence par `app.routes.ts` et ouvre le dossier de
la page correspondante. Le fichier `.html` décrit l’affichage, le `.ts` les
actions et le `.css` la mise en page. Les styles partagés sont dans
`src/styles.css`.

- `CatalogService` gère le titre recherché, les filtres et la pagination.
- `MovieService` appelle l’API films, transforme les réponses pour l’affichage
  et met les films en cache pour les fiches.
- `WatchlistService` charge les identifiants de `GET /api/me/watchlist/ids`
  et synchronise les ajouts et retraits avec l’API. `MovieService` charge les
  pages de `GET /api/me/watchlist`; `catalog.filters.ts` filtre et trie ces films
  dans Angular. « Ma liste » affiche 20 films par page et conserve ses filtres
  et son tri sur l'ensemble des films chargés.
- `movie-admin.component.ts` lit les formulaires et appelle `MovieService`
  pour ajouter, modifier ou supprimer un film.

Les URL d’API et le délai d’attente HTTP sont définis dans `core/api.config.ts`.

Prettier assure un formatage cohérent :

```bash
npm run format
npm run format:check
```

## Fonctionnement

- `CatalogService` lance la recherche par `MovieService`, qui envoie
  `title`, `genre`, `year`, `page` et `size` à `GET /api/movie/search`.
  Il attend 280 ms pendant la saisie et annule la recherche précédente
  quand les filtres changent. L’interface numérote les pages à partir de un,
  l’API à partir de zéro.
  Les affiches, titres, années et genres viennent du DTO `MovieSummary`.
  En cas d'erreur, l'interface affiche un message et un bouton pour réessayer ;
  aucun faux catalogue n'est substitué à la réponse de l'API.
- Les fiches `/films/:id` chargent leurs détails depuis
  `GET /api/movie/{id}` (`MovieResponse`), dont le résumé, la durée, les visuels
  et les acteurs. Le backend ne fournit pas d'endpoint de recommandations ;
  le frontend ne génère donc pas de films similaires.
- `MovieService` gère aussi `POST /api/movie` et
  `PUT/DELETE /api/movie/{id}`. Après un ajout, Angular revient à la première page,
  place le nouveau film en tête et défile jusqu’à sa carte. Après une modification,
  le formulaire recharge la page de résultats.
  Les commandes d'ajout, de modification et de suppression apparaissent après
  connexion à un compte portant `ROLE_ADMIN` dans le claim JWT `scope`. Le
  backend reste l'autorité pour autoriser ou refuser ces opérations.
- La page `/genres` organise les genres disponibles dans une grille bento.
  Chaque carte ouvre `/genres/<slug>` : le genre reste fixé sur cette page,
  avec les filtres d'année et de tri. Les liens fonctionnent aussi en accès
  direct, dans un nouvel onglet et avec le retour du navigateur.
  Les 19 visuels éditoriaux sont servis depuis `public/assets/genres`.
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
- Les visuels décoratifs de la page d’authentification sont servis depuis
  `public/assets`. Les polices et leurs replis sont déclarés dans
  `src/styles.css`. Un film sans affiche reçoit un visuel typographique.
- `AuthService` utilise les routes existantes : `POST /api/auth/register`,
  `POST /api/auth/login`, `POST /api/auth/refresh` (refresh token dans le body JSON) et
  `POST /api/auth/logout` (avec `{ "refreshToken": "..." }`). Le logout invalide
  le refresh token côté backend et efface la session frontend. Le JWT d'accès
  reste valide jusqu'à son expiration (5 minutes). Le profil utilisateur est
  disponible via `GET`, `PUT` et `DELETE /api/me`; l'interface ne propose pas
  encore de page dédiée au profil.
- La watchlist est stockée dans Neo4j sous forme de relations
  `(User)-[:WATCHLIST {addedAt}]->(Movie)`. Elle nécessite une session connectée.
  Le frontend charge les identifiants à la connexion, effectue les mutations de
  manière optimiste et revient à l’état précédent en cas d’erreur. La page
  « Ma liste » récupère les films par pages depuis le backend. Le cache local
  `neo4flix.backend-movie-cache` ne contient que les 150 films récemment reçus ;
  il ne stocke pas les identifiants de la watchlist.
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

## Si tu construis l’image Docker du frontend

Le fichier `nginx.conf.template` reste à fournir pour construire l’image
définie dans le [Dockerfile](Dockerfile). Le lancement local avec `npm start`
utilise le serveur de développement Angular.
