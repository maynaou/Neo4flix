import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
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
import { RatingResponse } from '../models/rating.model';

@Injectable({ providedIn: 'root' })
export class RatingService {
  private readonly http = inject(HttpClient);
  private readonly averages = signal<ReadonlyMap<string, number>>(new Map());
  private readonly averageRequests = new Map<string, Observable<number>>();

  getMovieAverage(movieId: string): Observable<number> {
    return this.http
      .get<number>(`${API_ENDPOINTS.rating}/movie/${movieId}`)
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map((average) => (typeof average === 'number' && Number.isFinite(average) ? average : 0)),
        tap((average) => this.storeAverage(movieId, average)),
      );
  }

  cachedAverage(movieId: string): number | null {
    return this.averages().get(movieId) ?? null;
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
    return this.http
      .get<number>(`${API_ENDPOINTS.rating}/me/movie/${movieId}`)
      .pipe(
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
    return this.http
      .put<RatingResponse>(`${API_ENDPOINTS.rating}/rate`, { movieId, rating })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        tap((response) => {
          if (typeof response.averageRating === 'number' && Number.isFinite(response.averageRating)) {
            this.storeAverage(movieId, response.averageRating);
          }
        }),
      );
  }

  deleteMyRating(movieId: string): Observable<{ message: string }> {
    return this.http
      .delete<{ message: string }>(`${API_ENDPOINTS.rating}/delete/${movieId}`)
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  private storeAverage(movieId: string, average: number): void {
    this.averages.update((averages) => {
      const next = new Map(averages);
      next.set(movieId, average);
      return next;
    });
  }
}
