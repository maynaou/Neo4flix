import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import {
  Observable,
  Subscription,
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

interface CatalogQuery {
  query: string;
  genre: string;
  year: string;
}

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);
  private readonly watchlist = inject(WatchlistService);
  private readonly moviesState = signal<MovieView[]>([]);
  readonly movies = this.moviesState.asReadonly();
  private readonly loadingState = signal(false);
  readonly loading = this.loadingState.asReadonly();
  private readonly errorState = signal(false);
  readonly error = this.errorState.asReadonly();
  readonly search = signal('');
  private readonly filtersState = signal({ genre: '', year: '' });
  private readonly pageState = signal(0);
  readonly page = this.pageState.asReadonly();
  private readonly totalPagesState = signal(0);
  readonly totalPages = this.totalPagesState.asReadonly();
  private readonly totalResultsState = signal(0);
  readonly totalResults = this.totalResultsState.asReadonly();
  readonly hasNextPage = computed(() => this.page() < this.totalPages());
  readonly hasPreviousPage = computed(() => this.page() > 1);
  private readonly cacheState = signal(this.readCache());
  readonly savedMovies = computed(() =>
    this.watchlist
      .ids()
      .map((id) => this.cacheState().get(id))
      .filter((movie): movie is MovieView => Boolean(movie)),
  );
  private readonly savedLoadingState = signal(false);
  readonly savedLoading = this.savedLoadingState.asReadonly();
  private readonly savedErrorState = signal(false);
  readonly savedError = this.savedErrorState.asReadonly();
  private readonly savedReload = signal(0);
  readonly genres = computed(() =>
    [...new Set(this.movies().flatMap((movie) => movie.genres))].sort((a, b) =>
      a.localeCompare(b, 'fr'),
    ),
  );
  readonly years = computed(() =>
    [
      ...new Set(
        this.movies()
          .map((movie) => movie.releaseYear)
          .filter((year): year is number => year !== null),
      ),
    ].sort((a, b) => b - a),
  );
  private query: CatalogQuery = { query: '', genre: '', year: '' };
  private activeRequest?: Subscription;
  private debounce?: ReturnType<typeof setTimeout>;
  private generation = 0;
  private readonly detailRequests = new Map<string, Observable<MovieView | undefined>>();
  private readonly detailedIds = new Set<string>();

  constructor() {
    effect(() => {
      const query = { query: this.search().trim(), ...this.filtersState() };
      untracked(() => this.schedule(query));
    });

    effect((onCleanup) => {
      const ids = this.watchlist.ids();
      this.savedReload();
      const missing = untracked(() => ids.filter((id) => !this.cacheState().has(id)));
      this.savedErrorState.set(false);
      this.savedLoadingState.set(missing.length > 0);
      const request = from(missing)
        .pipe(
          mergeMap(
            (id) =>
              this.getMovie(id).pipe(
                catchError(() => {
                  this.savedErrorState.set(true);
                  return of(undefined);
                }),
              ),
            4,
          ),
          finalize(() => this.savedLoadingState.set(false)),
        )
        .subscribe((movie) => {
          if (!movie) this.savedErrorState.set(true);
        });
      onCleanup(() => request.unsubscribe());
    });
  }

  setFilters(filters: { genre: string; year: string }): void {
    const previous = this.filtersState();
    if (previous.genre !== filters.genre || previous.year !== filters.year)
      this.filtersState.set(filters);
  }

  load(): void {
    if (this.loading()) return;
    clearTimeout(this.debounce);
    this.fetchPage(Math.max(1, this.page()));
  }

  nextPage(): void {
    if (!this.loading() && this.hasNextPage()) this.fetchPage(this.page() + 1);
  }
  previousPage(): void {
    if (!this.loading() && this.hasPreviousPage()) this.fetchPage(this.page() - 1);
  }
  reloadSaved(): void {
    this.savedReload.update((value) => value + 1);
  }

  getMovies(page = 0, size = 20): Observable<MoviePageResponse<MovieView>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<MoviePageResponse<MovieResponse>>(API_ENDPOINTS.movies, { params }).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map((response) => ({
        ...response,
        content: response.content.map(normalizeMovie),
      })),
    );
  }

  getMovie(id: string): Observable<MovieView | undefined> {
    const cached = untracked(() => this.cacheState().get(id));
    if (cached && this.detailedIds.has(id)) return of(cached);
    const inFlight = this.detailRequests.get(id);
    if (inFlight) return inFlight;
    const request = this.http
      .get<MovieResponse>(`${API_ENDPOINTS.movies}/${encodeURIComponent(id)}`)
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map(normalizeMovie),
        tap((result) => {
          this.detailedIds.add(id);
          this.remember([result]);
        }),
        finalize(() => this.detailRequests.delete(id)),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    this.detailRequests.set(id, request);
    return request;
  }

  createMovie(movie: MovieWriteRequest): Observable<MovieView> {
    return this.http.post<MovieResponse>(API_ENDPOINTS.movies, movie).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map(normalizeMovie),
      tap((result) => this.remember([result])),
    );
  }

  updateMovie(id: string, movie: MovieWriteRequest): Observable<MovieView> {
    return this.http
      .put<MovieResponse>(`${API_ENDPOINTS.movies}/${encodeURIComponent(id)}`, movie)
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map(normalizeMovie),
        tap((result) => this.remember([result])),
      );
  }

  deleteMovie(id: string): Observable<void> {
    return this.http
      .delete<void>(`${API_ENDPOINTS.movies}/${encodeURIComponent(id)}`)
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  similarMovies(_movie: MovieView): Observable<MovieView[]> {
    return of([]);
  }

  private schedule(query: CatalogQuery): void {
    this.query = query;
    clearTimeout(this.debounce);
    this.generation++;
    this.activeRequest?.unsubscribe();
    this.loadingState.set(true);
    this.errorState.set(false);
    this.debounce = setTimeout(() => this.fetchPage(1), query.query ? 280 : 0);
  }

  private fetchPage(page: number): void {
    const generation = ++this.generation;
    this.activeRequest?.unsubscribe();
    this.loadingState.set(true);
    this.errorState.set(false);
    let params = new HttpParams().set('page', page - 1).set('size', 20);
    if (this.query.query) params = params.set('title', this.query.query);
    if (this.query.genre) params = params.set('genre', this.query.genre);
    if (this.query.year) params = params.set('year', this.query.year);
    this.activeRequest = this.http
      .get<MoviePageResponse<MovieSummary>>(API_ENDPOINTS.movieSearch, { params })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map((response) => {
          if (!Array.isArray(response.content)) throw new Error('Invalid catalog response');
          return {
            movies: response.content.map(normalizeMovie),
            page: response.page + 1,
            totalPages: response.totalPages,
            totalResults: response.totalElements,
          };
        }),
        finalize(() => {
          if (generation === this.generation) this.loadingState.set(false);
        }),
      )
      .subscribe({
        next: (result) => {
          this.moviesState.set(result.movies);
          this.pageState.set(result.page);
          this.totalPagesState.set(result.totalPages);
          this.totalResultsState.set(result.totalResults);
          this.remember(result.movies);
        },
        error: () => this.errorState.set(true),
      });
  }

  private remember(movies: MovieView[]): void {
    const cache = new Map(untracked(() => this.cacheState()));
    movies.forEach((movie) => {
      const previous = cache.get(movie.id);
      cache.delete(movie.id);
      cache.set(movie.id, {
        ...movie,
        actors: movie.actors.length ? movie.actors : (previous?.actors ?? []),
        duration: movie.duration ?? previous?.duration,
      });
    });
    this.cacheState.set(cache);
    const saved = new Set(untracked(() => this.watchlist.ids()));
    const recent = [...cache.values()].slice(-150);
    const values = new Map<string, MovieView>(
      [...cache.values()].filter((movie) => saved.has(movie.id)).map((movie) => [movie.id, movie]),
    );
    recent.forEach((movie) => values.set(movie.id, movie));
    try {
      localStorage.setItem('neo4flix.backend-movie-cache', JSON.stringify([...values.values()]));
    } catch {
      /* Keep the cache in memory. */
    }
  }

  private readCache(): Map<string, MovieView> {
    try {
      const stored: unknown = JSON.parse(
        localStorage.getItem('neo4flix.backend-movie-cache') ?? '[]',
      );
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
