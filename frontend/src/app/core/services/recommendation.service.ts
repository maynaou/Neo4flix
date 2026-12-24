import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { RecommendationPage } from '../models/recommendation.model';

export interface RecommendationFilters {
  genre: string;
  year: string;
  page: number;
  size: number;
}

@Injectable({ providedIn: 'root' })
export class RecommendationService {
  private readonly http = inject(HttpClient);

  getRecommendations(filters: RecommendationFilters): Observable<RecommendationPage> {
    let params = new HttpParams().set('page', filters.page).set('size', filters.size);
    if (filters.genre.trim()) params = params.set('genre', filters.genre.trim());
    if (filters.year.trim()) params = params.set('year', filters.year.trim());
    return this.http
      .get<RecommendationPage>(API_ENDPOINTS.recommendation, { params })
      .pipe(timeout(API_REQUEST_TIMEOUT_MS), map(normalizePage));
  }

  getSimilarMovies(movieId: string, page = 0, size = 20): Observable<RecommendationPage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http
      .get<RecommendationPage>(
        `${API_ENDPOINTS.recommendation}/similar/${encodeURIComponent(movieId)}`,
        { params },
      )
      .pipe(timeout(API_REQUEST_TIMEOUT_MS), map(normalizePage));
  }
}

function normalizePage(response: RecommendationPage): RecommendationPage {
  const content = Array.isArray(response?.content)
    ? response.content.map((item) => ({
        ...item,
        genres: Array.isArray(item.genres) ? item.genres : [],
        reasons: Array.isArray(item.reasons) ? item.reasons : [],
      }))
    : [];
  return {
    content,
    page: typeof response?.page === 'number' ? response.page : 0,
    size: typeof response?.size === 'number' ? response.size : 20,
    totalElements: typeof response?.totalElements === 'number' ? response.totalElements : 0,
    totalPages: typeof response?.totalPages === 'number' ? response.totalPages : 0,
    last: response?.last === true,
  };
}
