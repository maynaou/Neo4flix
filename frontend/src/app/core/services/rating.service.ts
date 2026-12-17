import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of, throwError, timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { RatingResponse } from '../models/rating.model';

@Injectable({ providedIn: 'root' })
export class RatingService {
  private readonly http = inject(HttpClient);

  getMovieAverage(movieId: string): Observable<number> {
    return this.http
      .get<number>(`${API_ENDPOINTS.rating}/movie/${movieId}`)
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        map((average) => (typeof average === 'number' && Number.isFinite(average) ? average : 0)),
      );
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
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  deleteMyRating(movieId: string): Observable<{ message: string }> {
    return this.http
      .delete<{ message: string }>(`${API_ENDPOINTS.rating}/delete/${movieId}`)
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }
}
