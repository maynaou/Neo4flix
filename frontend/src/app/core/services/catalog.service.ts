import { DestroyRef, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, finalize, switchMap, timer } from 'rxjs';
import { MoviePageResponse, MovieView } from '../models/movie.model';
import { AuthService } from './auth.service';
import { MovieService } from './movie.service';

const SEARCH_DELAY_MS = 280;

interface RecentCreation {
  movieId: string;
  accountId: string | undefined;
  needsFocus: boolean;
}

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly movieService = inject(MovieService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly accountId = computed(() => this.auth.session()?.subject);
  private readonly result = signal<MoviePageResponse<MovieView> | null>(null);
  private readonly loadingState = signal(false);
  private readonly errorState = signal(false);
  private readonly genre = signal('');
  private readonly year = signal('');
  private readonly recentCreation = signal<RecentCreation | null>(null);
  private readonly creationForAccount = computed(() => {
    const creation = this.recentCreation();
    return creation?.accountId === this.accountId() ? creation : null;
  });
  private pageRequest?: Subscription;

  readonly search = signal('');
  readonly movies = computed(() => {
    const movies = this.result()?.content ?? [];
    const creation = this.creationForAccount();
    const newMovie = creation && this.movieService.cachedMovie(creation.movieId);
    return newMovie ? [newMovie, ...movies.filter((movie) => movie.id !== newMovie.id)] : movies;
  });
  readonly createdMovieToReveal = computed(() => {
    const creation = this.creationForAccount();
    return creation?.needsFocus ? creation.movieId : null;
  });
  readonly page = computed(() => (this.result()?.page ?? -1) + 1);
  readonly totalPages = computed(() => this.result()?.totalPages ?? 0);
  readonly hasPreviousPage = computed(() => this.page() > 1);
  readonly hasNextPage = computed(() => this.page() < this.totalPages());
  readonly loading = this.loadingState.asReadonly();
  readonly error = this.errorState.asReadonly();
  readonly genres = computed(() =>
    [...new Set(this.movies().flatMap((movie) => movie.genres))].sort((first, second) =>
      first.localeCompare(second, 'fr'),
    ),
  );
  readonly years = computed(() => {
    const years = this.movies().map((movie) => movie.releaseYear);
    return [...new Set(years.filter((year) => year !== null))].sort(
      (first, second) => second - first,
    );
  });

  constructor() {
    effect(() => {
      const filters = this.searchFilters();
      // A login or logout changes which catalog requests the API can serve.
      this.accountId();
      untracked(() => this.requestPage(1, filters.title ? SEARCH_DELAY_MS : 0));
    });
  }

  setFilters(filters: { genre: string; year: string }): void {
    this.genre.set(filters.genre);
    this.year.set(filters.year);
  }

  reload(): void {
    this.requestPage(Math.max(1, this.page()));
  }

  showCreatedMovie(movieId: string): void {
    this.search.set('');
    this.setFilters({ genre: '', year: '' });
    this.recentCreation.set({ movieId, accountId: this.accountId(), needsFocus: true });
    this.requestPage(1);
  }

  markCreatedMovieVisible(): void {
    this.recentCreation.update((creation) => creation && { ...creation, needsFocus: false });
  }

  previousPage(): void {
    if (!this.loading() && this.hasPreviousPage()) this.requestPage(this.page() - 1);
  }

  nextPage(): void {
    if (!this.loading() && this.hasNextPage()) this.requestPage(this.page() + 1);
  }

  removeMovie(id: string): void {
    if (this.recentCreation()?.movieId === id) this.recentCreation.set(null);
    this.result.update(
      (page) => page && { ...page, content: page.content.filter((movie) => movie.id !== id) },
    );
  }

  private searchFilters() {
    return { title: this.search().trim(), genre: this.genre(), year: this.year() };
  }

  private requestPage(page: number, delay = 0): void {
    this.pageRequest?.unsubscribe();
    this.loadingState.set(true);
    this.errorState.set(false);

    const filters = this.searchFilters();
    if (
      page !== 1 ||
      filters.title ||
      filters.genre ||
      filters.year ||
      !this.creationForAccount()
    ) {
      this.recentCreation.set(null);
    }
    this.pageRequest = timer(delay)
      .pipe(
        switchMap(() => this.movieService.searchMovies(filters, page - 1)),
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loadingState.set(false)),
      )
      .subscribe({
        next: (result) => this.result.set(result),
        error: () => this.errorState.set(true),
      });
  }
}
