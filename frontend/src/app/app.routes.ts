import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    title: 'Explorer · Neo4flix',
    loadComponent: () => import('./features/catalog/catalog.page').then((m) => m.CatalogPage),
    data: { mode: 'explore' },
  },
  {
    path: 'ma-liste',
    title: 'Ma liste · Neo4flix',
    loadComponent: () => import('./features/catalog/catalog.page').then((m) => m.CatalogPage),
    canActivate: [authGuard],
    data: { mode: 'watchlist' },
  },
  {
    path: 'notes',
    title: 'Mes notes · Neo4flix',
    loadComponent: () => import('./features/notes/notes.page').then((m) => m.NotesPage),
    canActivate: [authGuard],
  },
  {
    path: 'recommandations',
    title: 'Recommandations · Neo4flix',
    loadComponent: () =>
      import('./features/recommendations/recommendations.page').then(
        (m) => m.RecommendationsPage,
      ),
    canActivate: [authGuard],
  },
  {
    path: 'profil',
    title: 'Mon profil · Neo4flix',
    loadComponent: () => import('./features/profile/profile.page').then((m) => m.ProfilePage),
    canActivate: [authGuard],
  },
  {
    path: 'genres',
    title: 'Les genres · Neo4flix',
    loadComponent: () => import('./features/catalog/catalog.page').then((m) => m.CatalogPage),
    data: { mode: 'genres' },
  },
  {
    path: 'genres/:genre',
    title: 'Votre univers · Neo4flix',
    loadComponent: () => import('./features/catalog/catalog.page').then((m) => m.CatalogPage),
    data: { mode: 'genre' },
  },
  {
    path: 'films/:id',
    title: 'Le film · Neo4flix',
    loadComponent: () => import('./features/movies/movie.page').then((m) => m.MoviePage),
  },
  {
    path: 'films/:id/regarder',
    title: 'Regarder · Neo4flix',
    loadComponent: () => import('./features/movies/watch.page').then((m) => m.WatchPage),
    canActivate: [authGuard],
  },
  {
    path: 'connexion',
    title: 'Connexion · Neo4flix',
    loadComponent: () => import('./features/auth/auth.page').then((m) => m.AuthPage),
    data: { mode: 'login' },
  },
  {
    path: 'inscription',
    title: 'Inscription · Neo4flix',
    loadComponent: () => import('./features/auth/auth.page').then((m) => m.AuthPage),
    data: { mode: 'register' },
  },
  { path: '**', redirectTo: '' },
];
