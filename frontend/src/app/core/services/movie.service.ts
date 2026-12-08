import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import {
  EMPTY,
  Observable,
  catchError,
  finalize,
  from,
  map,
  mergeMap,
  of,
  shareReplay,
  tap,
  timeout,
} from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { normalizeMovie } from '../data/movie-normalization';
import {
  MoviePageResponse,
  MovieResponse,
  MovieSummary,
  MovieView,
  MovieWriteRequest,
} from '../models/movie.model';
import { WatchlistService } from './watchlist.service';

const PAGE_SIZE = 20;
const CACHE_KEY = 'neo4flix.backend-movie-cache';
const RECENT_MOVIE_LIMIT = 150;

interface SearchFilters {
  title: string;
  genre: string;
  year: string;
}

@Injectable({ providedIn: 'root' })
export class MovieService {
  private readonly http = inject(HttpClient);
  private readonly watchlist = inject(WatchlistService);
  private readonly cache = signal(this.readCache());
  private readonly detailsLoaded = new Set<string>();
  private readonly detailRequests = new Map<string, Observable<MovieView>>();
  private readonly savedLoadingState = signal(false);
  private readonly savedErrorState = signal(false);
  private readonly savedReload = signal(0);

  readonly savedMovies = computed(() => {
    const cache = this.cache();
    return this.watchlist.ids().flatMap((id) => {
      const movie = cache.get(id);
      return movie ? [movie] : [];
    });
  });
  readonly savedLoading = this.savedLoadingState.asReadonly();
  readonly savedError = this.savedErrorState.asReadonly();

  constructor() {
    effect((onCleanup) => {
      const ids = this.watchlist.ids();
      this.savedReload();
      const cache = untracked(this.cache);
      const request = untracked(() => this.loadSavedMovies(ids.filter((id) => !cache.has(id))));
      onCleanup(() => request.unsubscribe());
    });
  }

  searchMovies(filters: SearchFilters, page: number): Observable<MoviePageResponse<MovieView>> {
    let params = new HttpParams().set('page', page).set('size', PAGE_SIZE);
    if (filters.title) params = params.set('title', filters.title);
    if (filters.genre) params = params.set('genre', filters.genre);
    if (filters.year) params = params.set('year', filters.year);

    return this.http
      .get<MoviePageResponse<MovieSummary>>(API_ENDPOINTS.movieSearch, { params })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map((result) => ({ ...result, content: result.content.map(normalizeMovie) })),
        tap((result) => this.rememberMovies(result.content, 'summary')),
      );
  }

  cachedMovie(id: string): MovieView | undefined {
    return this.cache().get(id);
  }

  getMovie(id: string): Observable<MovieView> {
    const cached = untracked(() => this.cachedMovie(id));
    if (cached && this.detailsLoaded.has(id)) return of(cached);

    const pending = this.detailRequests.get(id);
    if (pending) return pending;

    const request: Observable<MovieView> = this.http.get<MovieResponse>(this.movieUrl(id)).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map(normalizeMovie),
      tap((movie) => {
        if (this.detailRequests.get(id) === request) this.rememberMovies([movie], 'details');
      }),
      finalize(() => {
        if (this.detailRequests.get(id) === request) this.detailRequests.delete(id);
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    this.detailRequests.set(id, request);
    return request;
  }

  createMovie(movie: MovieWriteRequest): Observable<MovieView> {
    return this.http.post<MovieResponse>(API_ENDPOINTS.movies, movie).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map(normalizeMovie),
      tap((created) => this.rememberMovies([created], 'details')),
    );
  }

  updateMovie(id: string, movie: MovieWriteRequest): Observable<MovieView> {
    return this.http.put<MovieResponse>(this.movieUrl(id), movie).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map(normalizeMovie),
      tap((updated) => {
        this.detailRequests.delete(id);
        this.rememberMovies([updated], 'details');
      }),
    );
  }

  deleteMovie(id: string): Observable<void> {
    return this.http.delete<void>(this.movieUrl(id)).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap(() => {
        this.detailRequests.delete(id);
        this.detailsLoaded.delete(id);
        this.watchlist.removeDeletedMovie(id);
        const cache = new Map(untracked(this.cache));
        cache.delete(id);
        this.updateCache(cache);
      }),
    );
  }

  reloadSaved(): void {
    this.savedReload.update((value) => value + 1);
  }

  private loadSavedMovies(ids: string[]) {
    this.savedLoadingState.set(ids.length > 0);
    this.savedErrorState.set(false);
    return from(ids)
      .pipe(
        mergeMap(
          (id) =>
            this.getMovie(id).pipe(
              catchError(() => {
                this.savedErrorState.set(true);
                return EMPTY;
              }),
            ),
          4,
        ),
        finalize(() => this.savedLoadingState.set(false)),
      )
      .subscribe();
  }

  private movieUrl(id: string): string {
    return `${API_ENDPOINTS.movies}/${encodeURIComponent(id)}`;
  }

  private rememberMovies(movies: readonly MovieView[], source: 'summary' | 'details'): void {
    const cache = new Map(untracked(this.cache));
    for (const movie of movies) {
      const previous = cache.get(movie.id);
      const entry = source === 'summary' && previous ? this.mergeSummary(previous, movie) : movie;
      if (source === 'details') this.detailsLoaded.add(movie.id);

      cache.delete(movie.id);
      cache.set(movie.id, entry);
    }
    this.updateCache(cache);
  }

  private mergeSummary(details: MovieView, summary: MovieView): MovieView {
    return {
      ...details,
      title: summary.title,
      releaseYear: summary.releaseYear,
      genres: summary.genres,
      poster: summary.poster,
    };
  }

  private updateCache(cache: Map<string, MovieView>): void {
    this.cache.set(cache);
    const savedIds = new Set(untracked(this.watchlist.ids));
    const movies = [...cache.values()];
    const recentStart = movies.length - RECENT_MOVIE_LIMIT;
    const storedMovies = movies.filter(
      (movie, index) => index >= recentStart || savedIds.has(movie.id),
    );
    try {
      localStorage.setItem(CACHE_KEY, JSON.stringify(storedMovies));
    } catch {
      // The in-memory cache is available when browser storage is unavailable.
    }
  }

  private readCache(): Map<string, MovieView> {
    try {
      const stored: unknown = JSON.parse(localStorage.getItem(CACHE_KEY) ?? '[]');
      if (!Array.isArray(stored)) return new Map();
      const movies = stored.filter(
        (movie): movie is MovieView =>
          movie &&
          typeof movie.id === 'string' &&
          typeof movie.title === 'string' &&
          Array.isArray(movie.genres) &&
          Array.isArray(movie.actors),
      );
      return new Map(movies.map((movie) => [movie.id, movie]));
    } catch {
      return new Map();
    }
  }
}
