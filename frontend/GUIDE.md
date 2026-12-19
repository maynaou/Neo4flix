# Comprendre le frontend de Neo4flix

Neo4flix est une application Angular 22. Le navigateur affiche le catalogue, les genres, les fiches
de films et « Ma liste ». Un compte administrateur peut aussi ajouter, modifier et supprimer des
films. L’interface appelle l’API Gateway pour l’authentification et les données des films.

## Parcours de lecture

1. [Lancer Angular et repérer les routes](#démarrer-en-local)
2. [Comprendre les composants, les services et les signaux](#les-concepts-angular-dans-le-code)
3. [Suivre les requêtes HTTP, les modèles et RxJS](#les-requêtes-http-et-les-modèles-de-film)
4. [Comprendre la session JWT](#connexion-inscription-et-session)
5. [Suivre la recherche, les fiches et l’administration](#recherche-genres-et-pagination)
6. [Pratiquer avec les outils du navigateur](#exercices-pour-suivre-le-code)

## Démarrer en local

Utilise une version de Node autorisée par le projet, par exemple Node 22 à partir de 22.22.3. Depuis
la racine du dépôt, installe les dépendances du fichier de verrouillage et démarre Angular.
[Versions et scripts](package.json)

```bash
cd frontend
npm ci
npm start
```

`npm start` lance le serveur de développement Angular. Ouvre `http://localhost:4200`. Pour les
parcours connectés, la passerelle doit répondre sur `http://localhost:8888`. Les deux ports forment
deux **origines** distinctes pour le navigateur. La passerelle envoie des en-têtes CORS qui
autorisent le navigateur à utiliser ses réponses depuis `http://localhost:4200`.
[URL de développement](src/environments/environment.development.ts) ·
[CORS de la passerelle](../backend/api-gateway/src/main/java/com/example/api_gateway/config/SecurityConfig.java)

| Commande depuis `frontend/` | À quoi elle sert                                                                                                   |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------ |
| `npm start`                 | Démarrer le serveur Angular de développement sur `localhost` et recompiler après une modification.                 |
| `npm run build`             | Compiler l’application pour la production dans `dist/neo4flix/browser` et vérifier le TypeScript et les templates. |
| `npm run format:check`      | Vérifier le formatage des fichiers TypeScript, HTML et CSS.                                                        |
| `npm run format`            | Appliquer le formatage Prettier à ces fichiers.                                                                    |

En développement, Angular remplace `environment.ts` par `environment.development.ts`. Les deux
fichiers contiennent actuellement `http://localhost:8888`. [Configuration Angular](angular.json) ·
[Environnement de production](src/environments/environment.ts)

## Du démarrage à la page affichée

Une **SPA** est une application qui charge un document HTML initial puis change de vue dans ce
document au fil de la navigation. Ici, `index.html` fournit la balise `<nfx-root>`. `main.ts`
démarre le composant `AppComponent` avec `bootstrapApplication()`. Son template contient les
éléments qui entourent les pages, dont la barre latérale, la recherche, la navigation mobile et la
région de notifications. `<router-outlet />` est l’emplacement où Angular affiche la page
correspondant à l’URL. [Document HTML](src/index.html) · [Démarrage](src/main.ts) ·
[Template principal](src/app/app.component.html)

```mermaid
flowchart LR
    A["index.html"] --> B["main.ts"]
    B --> C["AppComponent"]
    C --> D["router-outlet"]
    E["app.routes.ts"] --> D
    D --> F["Page Angular"]
    F --> G["Services"]
    G --> H["API Gateway"]
```

Dans `main.ts`, `provideRouter()` installe le routeur. `withComponentInputBinding()` connecte les
valeurs de la route aux entrées des pages, et `withInMemoryScrolling()` configure le défilement.
`provideHttpClient()` rend `HttpClient` injectable et enregistre `authInterceptor`.
`provideZonelessChangeDetection()` permet à Angular de mettre à jour les vues à partir des
notifications de l’application, dont les changements de signaux et les évènements liés dans les
templates. [Providers de l’application](src/main.ts)

| URL              | Page chargée  | Comment la route choisit le contenu                                                             |
| ---------------- | ------------- | ----------------------------------------------------------------------------------------------- |
| `/`              | `CatalogPage` | `data.mode = 'explore'` affiche le catalogue.                                                   |
| `/ma-liste`      | `CatalogPage` | `data.mode = 'watchlist'` affiche les films chargés depuis la watchlist Neo4j de l’utilisateur. |
| `/genres`        | `CatalogPage` | `data.mode = 'genres'` affiche les cartes de genres disponibles.                                |
| `/genres/:genre` | `CatalogPage` | `data.mode = 'genre'` et le paramètre `genre` identifient la bannière et le filtre à appliquer. |
| `/films/:id`     | `MoviePage`   | Le paramètre `id` désigne le film à charger.                                                    |
| `/connexion`     | `AuthPage`    | `data.mode = 'login'` active le formulaire de connexion.                                        |
| `/inscription`   | `AuthPage`    | `data.mode = 'register'` active le formulaire d’inscription.                                    |

`loadComponent()` charge le code d’une page au moment où Angular en a besoin. C’est le **chargement
différé**. La route `**` redirige les chemins inconnus vers l’accueil.
[Routes Angular](src/app/app.routes.ts)

### Relier une route aux entrées d’une page

`withComponentInputBinding()` fait correspondre les clés de la route aux noms publics des `input()`.
Par exemple, `/films/123` fournit la chaîne `'123'` à l’entrée déclarée avec
`readonly id = input.required<string>()`. La fiche lit ensuite cet identifiant avec `this.id()`.
[Fiche film](src/app/features/movies/movie.page.ts)

| Source dans la route | Entrée de la page                   | Exemple                                              |
| -------------------- | ----------------------------------- | ---------------------------------------------------- |
| Donnée `data.mode`   | `mode()`                            | `/ma-liste` fournit `watchlist`.                     |
| Segment `:id`        | `id()`                              | `/films/123` fournit `'123'`.                        |
| Segment `:genre`     | `routeGenre()` avec l’alias `genre` | `/genres/science-fiction` fournit `science-fiction`. |
| Requête `?inscrit=1` | `inscrit()`                         | `/connexion?inscrit=1` affiche la confirmation.      |

Une entrée facultative repasse à `undefined` lorsque la valeur disparaît de la route. Ainsi, en
revenant à `/connexion`, Angular retire la confirmation d’inscription.
[Entrées du catalogue](src/app/features/catalog/catalog.page.ts) ·
[Entrées d’authentification](src/app/features/auth/auth.page.ts)

## Les concepts Angular dans le code

### Composants, templates et directives

Un **composant** associe une classe TypeScript, un template HTML et, selon le composant, une feuille
CSS. Par exemple, `MovieCardComponent` définit le sélecteur `nfx-movie-card`. Son entrée
`input.required<MovieView>()` demande au parent de fournir un film. Dans `CatalogPage`,
`[movie]="movie"` transmet la valeur du film courant. Le détail d’une affiche et son bouton « Ma
liste » appartiennent à la carte.
[Classe de la carte](src/app/shared/movie-card/movie-card.component.ts) ·
[Template de la carte](src/app/shared/movie-card/movie-card.component.html)

| Syntaxe                                           | Ce qu’Angular fait                                                                            |
| ------------------------------------------------- | --------------------------------------------------------------------------------------------- |
| `{{ movie().title }}`                             | Lit le signal `movie()` et affiche son titre dans le HTML.                                    |
| `[src]="image"`                                   | Lie une propriété de l’élément à la valeur de `image`.                                        |
| `[attr.aria-pressed]="watchlist.has(movie().id)"` | Met à jour l’attribut d’accessibilité du bouton selon l’état de la liste.                     |
| `(click)="watchlist.toggle(movie())"`             | Appelle la méthode lorsque le bouton est activé.                                              |
| `@if (pageLoading())`                             | Affiche le bloc de chargement pendant la requête.                                             |
| `@for (movie of visibleMovies(); track movie.id)` | Affiche une carte par film. La clé `id` identifie les éléments quand la liste change d’ordre. |
| `(created)="showCreatedMovie($event)"`            | Reçoit l’identifiant émis par le composant d’administration après une création réussie.       |

Les composants sont **standalone**. Leur propriété `imports` référence les composants et directives
utilisés dans leurs templates. Une **directive** ajoute un comportement à un élément existant. Par
exemple, l’attribut `nfxReveal` ajoute une animation d’apparition à une section ou une carte.
[Page du catalogue](src/app/features/catalog/catalog.page.ts) ·
[Directives d’animation](src/app/shared/motion.directives.ts)

### Services et injection de dépendances

Un **service** regroupe des données et des opérations partagées. Angular fournit l’instance par
**injection de dépendances**. Avec `inject(MovieService)`, une page ou un autre service demande à
Angular l’instance configurée. `@Injectable({ providedIn: 'root' })` rend le service disponible à
l’échelle de l’application. Par exemple, le bouton d’une carte et le compteur de la barre latérale
utilisent la même instance de `WatchlistService`.
[Service de la liste](src/app/core/services/watchlist.service.ts) ·
[Composant principal](src/app/app.component.ts)

| Service                 | Responsabilité dans Neo4flix                                                                |
| ----------------------- | ------------------------------------------------------------------------------------------- |
| `AuthService`           | Inscription, connexion, session, renouvellement et déconnexion.                             |
| `CatalogService`        | Texte de recherche, filtres, page courante, chargement et ordre d’affichage après un ajout. |
| `MovieService`          | Requêtes HTTP liées aux films, conversion des réponses et cache des films.                  |
| `WatchlistService`      | Identifiants des films enregistrés pour la session active ou l’invité, persistance locale.  |
| `ToastService`          | Message temporaire affiché dans le composant principal.                                     |
| `PageTransitionService` | Navigation animée lors de l’ouverture d’une carte de genre.                                 |

### Signaux et mise à jour de l’écran

Un **signal** stocke une valeur et informe Angular lorsque cette valeur change. `catalog.search()`
lit le texte courant. `catalog.search.set('Interstellar')` le remplace. `update()` calcule une
nouvelle valeur à partir de l’ancienne, par exemple pour inverser l’état de la barre latérale. À
chaque lecture d’un signal dans un template, Angular sait quelle vue doit être actualisée. `OnPush`
s’appuie sur ces notifications pour cibler les mises à jour des composants.
[Signal de recherche](src/app/core/services/catalog.service.ts) ·
[Préférence de navigation](src/app/app.component.ts)

| Outil                 | Usage dans le projet                                                                                                                                                                                 |
| --------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `signal()`            | Stocke une valeur modifiable, telle que la recherche, la session ou le film ouvert.                                                                                                                  |
| `asReadonly()`        | Donne accès à la valeur sans exposer `set()`. Le service conserve les méthodes qui la modifient.                                                                                                     |
| `computed()`          | Dérive une valeur. `hasNextPage` compare la page courante au nombre total de pages. `isAdmin` découle de la session.                                                                                 |
| `effect()`            | Relance une action quand les signaux lus dans sa fonction changent. Le catalogue recharge sa première page après un changement de filtre ou de compte.                                               |
| `untracked()`         | Lit des signaux sans ajouter ces lectures aux dépendances de l’effet actif. La lecture du cache pendant le chargement d’une fiche évite de relancer le chargement lors d’une écriture dans ce cache. |
| `onCleanup()`         | Nettoie le travail issu d’une exécution de l’effet. La fiche s’abonne de nouveau au chargement quand l’identifiant change et libère l’abonnement précédent.                                          |
| `input()`             | Reçoit une valeur du composant parent ou du routeur. `MoviePage` utilise `input.required<string>()` pour son identifiant.                                                                            |
| `afterRenderEffect()` | Exécute une action après le rendu. Le catalogue peut ainsi cibler la carte d’un film créé une fois que son lien existe dans le DOM.                                                                  |

Une propriété en `readonly` dans une classe TypeScript protège la référence à la propriété. Si cette
propriété contient un signal modifiable, les méthodes `set()` et `update()` continuent de
fonctionner. `asReadonly()` expose une interface de lecture du signal.
[Exemples dans la fiche](src/app/features/movies/movie.page.ts) ·
[Exemples dans le catalogue](src/app/features/catalog/catalog.page.ts)

## Les requêtes HTTP et les modèles de film

`core/api.config.ts` assemble l’URL de la passerelle et les chemins des endpoints. Les requêtes de
connexion et de films ont un délai d’attente configuré à 12 secondes via `timeout()`. `MovieService`
construit les paramètres avec `HttpParams` et encode l’identifiant d’un film avec
`encodeURIComponent()` dans les URL de détail, modification et suppression.
[Configuration de l’API](src/app/core/api.config.ts) ·
[Service films](src/app/core/services/movie.service.ts)

| Requête utilisée par Angular | Réponse ou effet                                                                      |
| ---------------------------- | ------------------------------------------------------------------------------------- |
| `GET /api/movie/search`      | Une page de résumés de films, avec le nombre total de pages et de résultats.          |
| `GET /api/movie/{id}`        | Le détail du film demandé.                                                            |
| `POST /api/movie`            | Crée un film et renvoie sa fiche, dont l’identifiant généré.                          |
| `PUT /api/movie/{id}`        | Modifie le film et renvoie sa fiche actualisée.                                       |
| `DELETE /api/movie/{id}`     | Supprime le film. Angular retire ensuite l’entrée de son cache et de la liste active. |

Une **interface TypeScript** décrit la forme d’un objet au compilateur. Un **DTO**, pour _Data
Transfer Object_, décrit une donnée échangée avec l’API. L’annotation `get<MovieResponse>()` donne
un type à la réponse attendue. Quand le code doit contrôler des valeurs à l’exécution, par exemple
des données relues dans `localStorage`, il effectue ses propres vérifications.
[Types des films](src/app/core/models/movie.model.ts) ·
[Lecture du cache](src/app/core/services/movie.service.ts)

| Type                   | Contenu                                                                                                                                         |
| ---------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `MovieSummary`         | Identifiant, titre, année, genre et URL de l’affiche.                                                                                           |
| `MovieResponse`        | Résumé complété par le synopsis, les acteurs, la durée en minutes et le visuel de fond.                                                         |
| `MovieWriteRequest`    | Valeurs envoyées lors d’un ajout ou d’une modification.                                                                                         |
| `MovieView`            | Film prêt à être affiché dans le catalogue, une carte ou la fiche.                                                                              |
| `MoviePageResponse<T>` | Enveloppe paginée dont `content` est un tableau de `T`. Une recherche convertit `MovieSummary` en `MovieView` à l’intérieur de cette enveloppe. |

`normalizeMovie()` convertit la réponse API en `MovieView`. Par exemple, `posterUrl` devient
`poster`, une durée de 169 minutes devient `2 h 49` et une liste d’acteurs absente devient `[]` pour
que le template puisse la parcourir. Le modèle garde aussi `runtimeMinutes` pour préremplir le champ
numérique de modification. `?.` permet de lire une propriété lorsqu’un objet est disponible et `??`
fournit une valeur par défaut pour `null` ou `undefined`.
[Conversion des données de film](src/app/core/data/movie-normalization.ts)

### Comprendre RxJS dans une méthode de service

Un **Observable** représente un résultat qui peut arriver plus tard. Pour une requête `HttpClient`,
`subscribe()` lance la requête et reçoit le résultat dans `next` ou l’échec dans `error`. Le
`pipe()` ajoute des étapes à ce résultat. Un signal sert ensuite à rendre l’état disponible au
template. Par exemple, la fiche passe `loading` à `true` au départ, écrit le film dans `next` et
remet `loading` à `false` dans `finalize()`.
[Exemple avec la fiche film](src/app/features/movies/movie.page.ts)

`searchMovies()` fournit cet Observable au catalogue, qui s’y abonne pour afficher la page. Lis le
flux dans l’ordre des lignes, depuis le `get()` qui construit la requête jusqu’à `rememberMovies()`
qui alimente le cache. [Extrait de MovieService](src/app/core/services/movie.service.ts)

```ts
return this.http.get<MoviePageResponse<MovieSummary>>(API_ENDPOINTS.movieSearch, { params }).pipe(
  timeout(API_REQUEST_TIMEOUT_MS),
  map((result) => ({ ...result, content: result.content.map(normalizeMovie) })),
  tap((result) => this.rememberMovies(result.content, 'summary')),
);
```

Ici, le premier `map()` est l’opérateur RxJS qui transforme une réponse entière. Le `map()` sur
`result.content` appartient aux tableaux JavaScript et convertit chaque film de cette réponse.
`...result` recopie les informations de pagination dans le nouvel objet.

| Opérateur ou méthode       | Exemple dans Neo4flix                                                                                                                             |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| `map()`                    | Convertit le JSON d’un film avec `normalizeMovie()`.                                                                                              |
| `tap()`                    | Écrit la réponse convertie dans le cache tout en transmettant le même film au reste du flux.                                                      |
| `timer()` et `switchMap()` | Démarrent la requête de recherche après le délai de saisie. `switchMap()` passe de l’émission du minuteur à l’Observable HTTP.                    |
| `unsubscribe()`            | Annule l’abonnement de recherche précédent. Une saisie rapide laisse ainsi la requête la plus récente alimenter la page.                          |
| `catchError()`             | Traite un échec. L’intercepteur peut tenter un renouvellement sur un `401`. Le chargement de « Ma liste » peut continuer après l’échec d’un film. |
| `finalize()`               | Libère un état de chargement ou une référence lorsque le flux se termine, échoue ou est désabonné.                                                |
| `shareReplay()`            | Partage une requête déjà lancée et sa réponse entre plusieurs abonnés, par exemple le détail d’un film.                                           |
| `takeUntilDestroyed()`     | Lie la durée de l’abonnement à la durée de vie de l’instance Angular qui le crée.                                                                 |

## Connexion, inscription et session

`AuthPage` utilise un **formulaire réactif**. `FormBuilder` crée un groupe de contrôles et le
TypeScript installe les validateurs du mode courant. À l’inscription, le formulaire vérifie le
format de l’email, la longueur et le format du nom d’utilisateur, ainsi qu’une longueur minimale de
huit caractères pour le mot de passe. Un champ invalide affiche son erreur lorsqu’il a été visité ou
qu’une soumission a eu lieu. Le bouton est bloqué pendant la requête et un résumé d’erreurs peut
recevoir le focus. [Logique du formulaire](src/app/features/auth/auth.page.ts) ·
[Champs et retours du formulaire](src/app/features/auth/auth.page.html)

Dans le template, `[formGroup]="form"` relie le formulaire HTML au groupe créé en TypeScript.
`formControlName="password"` relie le champ au contrôle `password`. `(ngSubmit)` transmet la
soumission à `submit()`, qui lit les valeurs et choisit le bon appel à `AuthService`.
[Template du formulaire](src/app/features/auth/auth.page.html)

1. **Inscription.** `POST /api/auth/register` envoie le nom d’utilisateur, l’email et le mot de
   passe. Après réussite, Angular ouvre `/connexion?inscrit=1` pour afficher la confirmation.
2. **Connexion.** `POST /api/auth/login` envoie `identifier`, qui peut être l’email ou le nom
   d’utilisateur, et `password`. La réponse contient `accessToken` et `refreshToken`. Angular
   démarre la session et ouvre le catalogue.
3. **Lecture de la session.** Angular décode la partie centrale du **JWT**, un jeton signé émis par
   le serveur. `sub` fournit l’identifiant du compte, `scope` indique ses rôles et `exp` indique
   l’expiration en secondes. Le frontend convertit `exp` en millisecondes pour programmer le
   renouvellement. Le signal `isAdmin` utilise `ROLE_ADMIN` pour afficher les commandes
   d’administration. La passerelle vérifie le JWT et transmet l’identité dans `X-User-Id` et
   `X-User-Role`; les services vérifient ensuite les droits. [Service de session](src/app/core/services/auth.service.ts) ·
   [Autorisation des films côté serveur](../backend/movie-service/src/main/java/com/example/movie_service/web/MovieController.java)
4. **Requête protégée.** L’intercepteur ajoute `Authorization: Bearer <accessToken>` aux requêtes
   vers l’API hors de `/api/auth/` quand une session existe. Il clone la requête Angular pour
   changer l’en-tête. [Intercepteur HTTP](src/app/core/interceptors/auth.interceptor.ts)
5. **Renouvellement.** `AuthService` prévoit un renouvellement 15 secondes avant l’expiration. Un
   `401` avec session peut aussi déclencher `POST /api/auth/refresh` (refresh token dans le body JSON), puis une nouvelle
   tentative de la requête d’origine. Les renouvellements qui se chevauchent partagent une requête.
   Si le renouvellement échoue, le service efface la session locale.
   [Renouvellement de la session](src/app/core/services/auth.service.ts)
6. **Déconnexion.** Angular efface d’abord la session locale. S’il dispose du jeton de
   renouvellement, il l’envoie à `POST /api/auth/logout` pour que le serveur le révoque.
   [Déconnexion](src/app/core/services/auth.service.ts)
7. **Profil.** `GET`, `PUT` et `DELETE /api/me` utilisent uniquement l’identifiant transmis par
   la passerelle dans `X-User-Id`. Les réponses de profil excluent le mot de passe; sa modification
   demande le mot de passe actuel.

## Recherche, genres et pagination

La barre de recherche se trouve dans `AppComponent`. Son évènement `input` met à jour
`catalog.search`. Le raccourci `Ctrl+K` ou `⌘+K` place le focus sur le champ. Soumettre le
formulaire de recherche ouvre `/#catalogue`. Le texte et la recherche sont partagés entre cette
barre et la page du catalogue grâce au service injecté.
[Recherche principale](src/app/app.component.ts) ·
[Template de navigation](src/app/app.component.html)

1. Sur le catalogue, `CatalogPage` transmet le genre et l’année choisis à `CatalogService`.
2. Un `effect()` lit le titre, le genre, l’année et l’identifiant du compte. Il demande la première
   page lorsque l’une de ces valeurs change.
3. `requestPage()` annule l’abonnement précédent. Un titre saisi déclenche un délai de 280 ms. La
   pagination et le choix d’un filtre sans titre lancent la requête sans ce délai de saisie.
4. `MovieService.searchMovies()` ajoute les filtres présents à `GET /api/movie/search` et demande 20
   films par page. L’interface commence à la page 1 et l’API à la page 0.
5. Le service normalise les films et alimente son cache. `CatalogService` expose le résultat et les
   compteurs sous forme de signaux. Le template passe du chargement à la grille, à un message de
   résultat vide ou à un message d’échec avec un bouton de reprise.
   [État et requêtes du catalogue](src/app/core/services/catalog.service.ts) ·
   [Template du catalogue](src/app/features/catalog/catalog.page.html)

Une recherche par titre, genre et année peut produire une requête comme celle-ci.

```http
GET /api/movie/search?page=0&size=20&title=Interstellar&genre=Science-fiction&year=2014
```

Le catalogue suit l’ordre renvoyé par l’API, actuellement par titre puis identifiant. Les options de
genre et d’année proviennent des films chargés dans le catalogue. Sur `/genres`, la page croise les
genres disponibles avec les profils éditoriaux de `genre.data.ts`. Sur `/genres/science-fiction`, le
`slug`, une forme de nom adaptée à l’URL, désigne le profil « Science-fiction » et verrouille le
filtre sur ce genre. Le carrousel de l’accueil reçoit les trois premiers films de la sélection
courante. [Profils de genres](src/app/features/catalog/genres/genre.data.ts) ·
[Page Catalogue](src/app/features/catalog/catalog.page.ts) ·
[Ordre de recherche du serveur](../backend/movie-service/src/main/java/com/example/movie_service/repository/MovieSearchRepository.java)

## Fiche film, « Ma liste » et cache

### Ouvrir une fiche

Le lien d’une carte pointe vers `/films/:id`. Le routeur renseigne l’entrée `id()`. `MoviePage`
appelle `getMovie(id)` et met le titre de l’onglet à jour avec le nom du film. Un statut `404`
affiche un écran de film introuvable. Les autres échecs proposent de réessayer. La fiche affiche
l’année, les genres, les acteurs, le synopsis, la durée et les visuels disponibles.
[Chargement de la fiche](src/app/features/movies/movie.page.ts) ·
[Affichage de la fiche](src/app/features/movies/movie.page.html)

Le bouton « Partager le film » utilise l’interface de partage native si le navigateur l’expose. Le
code prévoit aussi la copie du lien et un message indiquant où retrouver l’URL si le partage échoue.
Une personne qui ouvre ce lien accède à la même route et utilise sa propre session pour charger le
film. [Partage de la fiche](src/app/features/movies/movie.page.ts)

### Comprendre les données conservées

| Où                   | Données                                                                                   | Durée et usage                                                                                 |
| -------------------- | ----------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| Signaux des services | Résultats de recherche, chargement, erreurs, session active et état du dernier ajout.     | Valeurs en mémoire pendant l’exécution de l’application.                                       |
| `sessionStorage`     | `neo4flix.session`, qui contient les deux jetons et les informations de session dérivées. | La session peut être relue après un rafraîchissement du même onglet.                           |
| `localStorage`       | `neo4flix.backend-movie-cache`.                                                           | Cache des 150 films récemment reçus du backend; aucun identifiant de watchlist n’y est stocké. |
| `localStorage`       | `neo4flix.sidebar.collapsed`.                                                             | Préférence d’ouverture ou de réduction de la barre latérale.                                   |

« Ma liste » hydrate les identifiants depuis le backend et charge les films par pages depuis
`GET /api/me/watchlist`. Le bouton `toggle()` met à jour le signal de façon optimiste, puis envoie
un `PUT` ou un `DELETE`; en cas d’échec, il rétablit l’état précédent et affiche un toast. Le
filtrage de la liste combine titre, année, genres et acteurs pour le texte saisi, en ignorant la
casse et les accents. Le tri par titre ou année de sortie s’applique à cette liste dans Angular.
[Identifiants enregistrés](src/app/core/services/watchlist.service.ts) ·
[Chargement des films enregistrés](src/app/core/services/movie.service.ts) ·
[Filtres locaux](src/app/features/catalog/catalog.filters.ts)

Un **cache** est une copie destinée à réutiliser une donnée déjà obtenue. `MovieService` utilise une
`Map` pour retrouver un film par son identifiant et un `Set` pour repérer les films dont les détails
ont déjà été chargés pendant l’exécution courante. Si deux écrans demandent le même détail pendant
une requête, ils partagent son Observable. Une réponse de recherche actualise le titre, l’année,
l’affiche et les genres. La fusion garde le synopsis, la durée et les acteurs déjà obtenus. Les
réponses détaillées d’une création ou d’une modification remplacent l’entrée correspondante.
[Cache et fusion des données](src/app/core/services/movie.service.ts)

## Ajouter, modifier et supprimer un film

`MovieAdminComponent` contient le formulaire utilisé pour ajouter et modifier un film et le dialogue
de confirmation de suppression. Les fenêtres sont des éléments HTML natifs `<dialog>`. `@ViewChild`
récupère leurs éléments et `showModal()` ouvre la fenêtre, place le focus dedans et rend
l’arrière-plan inactif. Avant l’ouverture, `detectChanges()` synchronise le titre et les valeurs
avec le film sélectionné. Le formulaire donne le focus au titre et la confirmation de suppression à
« Annuler ». Les boutons restent visibles pendant le défilement des champs.
[Logique d’administration](src/app/features/catalog/movie-admin/movie-admin.component.ts) ·
[Formulaires et confirmation](src/app/features/catalog/movie-admin/movie-admin.component.html) ·
[Styles des fenêtres](src/app/features/catalog/movie-admin/movie-admin.component.css)

Le formulaire utilise la validation HTML native. `required` rend le titre et l’année obligatoires.
`min` et `max` bornent l’année de 1888 à 2200 et `type="url"` vérifie le format des liens des
visuels. À la soumission, `FormData` lit les valeurs. `readMovieForm()` retire les espaces
superflus, convertit les nombres et transforme les genres et acteurs séparés par des virgules en
tableaux. Le signal `saving` représente la requête en cours. Sur un `409`, le formulaire explique le
doublon de titre et d’année, conserve les valeurs saisies et permet une nouvelle tentative.
[Lecture et soumission du formulaire](src/app/features/catalog/movie-admin/movie-admin.component.ts)

### Suivre un ajout jusqu’à sa carte

```mermaid
sequenceDiagram
    actor Admin as Administrateur
    participant Form as MovieAdminComponent
    participant Movies as MovieService
    participant API as Passerelle
    participant Catalog as CatalogPage et CatalogService
    Admin->>Form: Soumet le formulaire
    Form->>Movies: createMovie(movie)
    Movies->>API: POST /api/movie
    API-->>Movies: Film créé avec son ID
    Movies-->>Form: Film normalisé et mis en cache
    Form->>Catalog: Émet created avec l’identifiant
    Catalog->>Movies: Recharge la première page
    Movies->>API: GET /api/movie/search avec page=0
    API-->>Movies: Résultats paginés
    Movies-->>Catalog: Page de films normalisés
    Catalog-->>Admin: Place le film en premier et révèle sa carte
```

Le composant d’administration émet `created` après le succès du `POST`. Le catalogue réinitialise
les filtres et revient à la première page. Si l’ajout a eu lieu sur une page de genre, `CatalogPage`
ouvre d’abord le catalogue général. `CatalogService` retrouve le film créé dans le cache et le place
en tête. Il retire son éventuelle seconde occurrence du tableau affiché. Cette priorité concerne le
dernier ajout du compte actif. Au changement de page ou à l’application d’un filtre, le catalogue
reprend l’ordre de l’API. Après le rendu, `revealCreatedMovie()` focalise le lien de la carte et la
fait défiler dans la zone visible, une fois par ajout.
[Évènement de création](src/app/features/catalog/movie-admin/movie-admin.component.ts) ·
[Ordre d’affichage](src/app/core/services/catalog.service.ts) ·
[Focus sur la carte](src/app/features/catalog/catalog.page.ts)

### Modifier et supprimer

- **Modifier.** Le clic lance `getMovie(id)` pour préremplir la fiche complète.
  `PUT /api/movie/{id}` enregistre les valeurs. Après succès, Angular actualise le cache, recharge
  les résultats et ramène le focus au titre du catalogue.
  [Modification](src/app/features/catalog/movie-admin/movie-admin.component.ts) ·
  [Actualisation du cache](src/app/core/services/movie.service.ts)
- **Supprimer.** Le dialogue affiche le titre, l’année et l’affiche, avec une confirmation
  explicite. Après succès du `DELETE`, Angular retire le film du cache, de la liste active et de la
  page courante, puis recharge le catalogue. En cas d’échec, la fenêtre indique que l’action peut
  être retentée.
  [Confirmation de suppression](src/app/features/catalog/movie-admin/movie-admin.component.html) ·
  [Suppression](src/app/features/catalog/movie-admin/movie-admin.component.ts)

## Styles et animations

`src/styles.css` contient les variables CSS partagées, dont `--cherry` pour le rouge de marque,
`--surface` pour les panneaux et `--heading` pour les titres. Les feuilles CSS des composants
définissent des mises en page locales, par exemple celles des dialogues ou de la fiche. Les requêtes
`@media` adaptent les grilles, les espacements et la navigation à la largeur de l’écran. La barre
latérale peut se replier sur ordinateur et une barre basse apparaît sur mobile.
[Styles globaux](src/styles.css) · [Identité visuelle](design-system/neo4flix/pages/application.md)

Le dossier `public/` fournit les fichiers servis tels quels, notamment les visuels de genres dans
`/assets/genres/`. Les affiches des films sont principalement des URL reçues de l’API. Si une
affiche manque ou échoue au chargement, la carte sait afficher un visuel de secours. Les
déclarations de polices Inter et Space Grotesk dans le CSS indiquent les chemins des fichiers
attendus et les polices de repli. [Configuration des assets](angular.json) ·
[Gestion de l’affiche de carte](src/app/shared/movie-card/movie-card.component.ts)

**GSAP** anime les éléments de la page. Une `timeline()` coordonne plusieurs mouvements.
`ScrollTrigger` lance des effets lorsque des sections arrivent dans la zone visible et aide à
recalculer leurs positions après un changement de mise en page. `gsap.matchMedia()` applique les
animations selon la largeur et la préférence `prefers-reduced-motion`. `revert()` nettoie les
animations à la destruction du composant ou quand les conditions changent.
[Directives GSAP](src/app/shared/motion.directives.ts)

- Le carrousel utilise des signaux pour la sélection et l’état de transition. Ses contrôles
  permettent de passer au film précédent ou suivant.
  [Carrousel du catalogue](src/app/features/catalog/hero-slider/hero-slider.component.ts)
- L’ouverture d’un genre passe par `PageTransitionService` pour coordonner le volet animé et la
  navigation. La carte garde un vrai lien vers la page de genre.
  [Carte de genre](src/app/features/catalog/genres/genre-card.component.html) ·
  [Service de transition](src/app/core/services/page-transition.service.ts)
- La barre latérale utilise une directive qui synchronise la largeur du menu et l’apparition de ses
  libellés. Les fenêtres d’administration ont leurs propres transitions CSS et respectent aussi la
  préférence de mouvement réduit.
  [Animation du menu](src/app/shared/sidebar/sidebar-motion.directive.ts) ·
  [Styles des fenêtres](src/app/features/catalog/movie-admin/movie-admin.component.css)

## Exercices pour suivre le code

1. **Suis une recherche.** Ouvre l’onglet Réseau du navigateur, saisis un titre et regarde les
   paramètres de `/api/movie/search`. Passe à la page suivante pour voir la différence entre
   l’indice envoyé et le numéro affiché.
2. **Suis un film de l’API au template.** Ouvre une fiche, puis compare `posterUrl` et
   `runtimeMinutes` dans la réponse avec `poster` et `duration` dans `normalizeMovie()`.
3. **Suis « Ma liste ».** Connecte-toi, enregistre un film, ouvre `/ma-liste`, puis recharge la
   page. Dans l’onglet Réseau, vérifie `PUT /api/me/watchlist/{movieId}`, puis les lectures
   `GET /api/me/watchlist/ids` et `GET /api/me/watchlist`.
4. **Suis le dernier ajout.** Avec un compte administrateur de test, ajoute un film depuis une page
   de genre ou la deuxième page. Suis le `POST`, le rechargement de la première page et le
   déplacement du focus vers la carte qui vient d’être créée.
5. **Vérifie une modification de code.** Lance `npm run format:check` et `npm run build`. Vérifie
   ensuite le parcours concerné dans le navigateur. La suite de tests Angular reste à configurer
   dans le projet.

Les notes de films, la moyenne des notes, les recommandations personnalisées, la gestion complète du
profil et le parcours de double authentification restent à raccorder au frontend. Les fiches et le
carrousel actuels utilisent les données du catalogue.
[Routes et écrans présents](src/app/app.routes.ts) ·
[Contrat HTTP actuel](src/app/core/api.config.ts)
