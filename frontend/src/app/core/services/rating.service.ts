import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import {
  Observable,
  catchError,
  finalize,
  map,
  of,
  shareReplay,
  tap,
  throwError,
  timeout,
} from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { RatingResponse, UserMovieRating } from '../models/rating.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class RatingService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly accountId = computed(() => this.auth.session()?.subject ?? null);
  private readonly averages = signal<ReadonlyMap<string, number>>(new Map());
  private readonly averageRequests = new Map<string, Observable<number>>();
  private readonly myRatingsState = signal<ReadonlyMap<string, UserMovieRating>>(new Map());
  private readonly myRatingsLoadingState = signal(false);
  private readonly myRatingsErrorState = signal(false);
  private readonly myRatingsReload = signal(0);

  readonly myRatings = this.myRatingsState.asReadonly();
  readonly myRatingsLoading = this.myRatingsLoadingState.asReadonly();
  readonly myRatingsError = this.myRatingsErrorState.asReadonly();

  constructor() {
    effect((onCleanup) => {
      const accountId = this.accountId();
      this.myRatingsReload();
      if (!accountId) {
        this.myRatingsState.set(new Map());
        this.myRatingsLoadingState.set(false);
        this.myRatingsErrorState.set(false);
        return;
      }

      this.myRatingsLoadingState.set(true);
      this.myRatingsErrorState.set(false);
      const request = this.getMyRatings()
        .pipe(
          finalize(() => {
            if (this.accountId() === accountId) this.myRatingsLoadingState.set(false);
          }),
        )
        .subscribe({
          next: (entries) => {
            if (this.accountId() !== accountId) return;
            const ratings = new Map<string, UserMovieRating>();
            for (const entry of entries) ratings.set(entry.movieId, entry);
            this.myRatingsState.set(ratings);
            this.storeAverages(ratings);
          },
          error: () => {
            if (this.accountId() !== accountId) return;
            this.myRatingsErrorState.set(true);
          },
        });
      onCleanup(() => request.unsubscribe());
    });
  }

  getMovieAverage(movieId: string): Observable<number> {
    return this.http.get<number>(`${API_ENDPOINTS.rating}/movie/${movieId}`).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map((average) => (typeof average === 'number' && Number.isFinite(average) ? average : 0)),
      tap((average) => this.storeAverage(movieId, average)),
    );
  }

  getMyRatings(): Observable<UserMovieRating[]> {
    return this.http.get<unknown>(`${API_ENDPOINTS.rating}/me`).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map((response) => {
        if (!Array.isArray(response)) return [];
        return response
          .map(normalizeUserRating)
          .filter((entry): entry is UserMovieRating => entry !== null);
      }),
    );
  }

  cachedAverage(movieId: string): number | null {
    return this.averages().get(movieId) ?? null;
  }

  cachedMyRating(movieId: string): number | null {
    return this.myRatingsState().get(movieId)?.rating ?? null;
  }

  loadMovieAverage(movieId: string): Observable<number> {
    const pending = this.averageRequests.get(movieId);
    if (pending) return pending;

    const request = this.getMovieAverage(movieId).pipe(
      finalize(() => {
        if (this.averageRequests.get(movieId) === request) this.averageRequests.delete(movieId);
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    this.averageRequests.set(movieId, request);
    return request;
  }

  getMyRating(movieId: string): Observable<number | null> {
    return this.http.get<number>(`${API_ENDPOINTS.rating}/me/movie/${movieId}`).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      map((rating) => (typeof rating === 'number' && Number.isFinite(rating) ? rating : null)),
      catchError((error: unknown) =>
        error instanceof HttpErrorResponse && error.status === 404
          ? of(null)
          : throwError(() => error),
      ),
    );
  }

  rateMovie(movieId: string, rating: number): Observable<RatingResponse> {
    return this.http.put<RatingResponse>(`${API_ENDPOINTS.rating}/rate`, { movieId, rating }).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap((response) => {
        const ownRating =
          typeof response.rating === 'number' && Number.isFinite(response.rating)
            ? response.rating
            : rating;
        const average =
          typeof response.averageRating === 'number' && Number.isFinite(response.averageRating)
            ? response.averageRating
            : (untracked(this.myRatings).get(movieId)?.averageRating ?? 0);
        const count =
          typeof response.ratingCount === 'number' && Number.isFinite(response.ratingCount)
            ? response.ratingCount
            : (untracked(this.myRatings).get(movieId)?.ratingCount ?? 0);
        this.storeMyRating({
          movieId,
          rating: ownRating,
          averageRating: average,
          ratingCount: count,
        });
        if (typeof response.averageRating === 'number' && Number.isFinite(response.averageRating)) {
          this.storeAverage(movieId, response.averageRating);
        }
      }),
    );
  }

  deleteMyRating(movieId: string): Observable<{ message: string }> {
    return this.http.delete<{ message: string }>(`${API_ENDPOINTS.rating}/delete/${movieId}`).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap(() => this.removeMyRating(movieId)),
    );
  }

  reloadMyRatings(): void {
    this.myRatingsReload.update((value) => value + 1);
  }

  private storeMyRating(entry: UserMovieRating): void {
    this.myRatingsState.update((ratings) => {
      const next = new Map(ratings);
      next.set(entry.movieId, entry);
      return next;
    });
  }

  private removeMyRating(movieId: string): void {
    this.myRatingsState.update((ratings) => {
      if (!ratings.has(movieId)) return ratings;
      const next = new Map(ratings);
      next.delete(movieId);
      return next;
    });
  }

  private storeAverages(ratings: ReadonlyMap<string, UserMovieRating>): void {
    if (!ratings.size) return;
    this.averages.update((averages) => {
      const next = new Map(averages);
      for (const entry of ratings.values()) next.set(entry.movieId, entry.averageRating);
      return next;
    });
  }

  private storeAverage(movieId: string, average: number): void {
    this.averages.update((averages) => {
      const next = new Map(averages);
      next.set(movieId, average);
      return next;
    });
  }
}

function normalizeUserRating(value: unknown): UserMovieRating | null {
  if (!value || typeof value !== 'object') return null;
  const entry = value as Record<string, unknown>;
  if (typeof entry['movieId'] !== 'string' || !entry['movieId'].trim()) return null;
  if (typeof entry['rating'] !== 'number' || !Number.isFinite(entry['rating'])) return null;
  return {
    movieId: entry['movieId'],
    rating: entry['rating'],
    averageRating:
      typeof entry['averageRating'] === 'number' && Number.isFinite(entry['averageRating'])
        ? entry['averageRating']
        : 0,
    ratingCount:
      typeof entry['ratingCount'] === 'number' && Number.isFinite(entry['ratingCount'])
        ? entry['ratingCount']
        : 0,
  };
}
