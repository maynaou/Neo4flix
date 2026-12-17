import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { MovieView } from '../models/movie.model';
import { AuthService } from './auth.service';
import { ToastService } from './toast.service';

@Injectable({ providedIn: 'root' })
export class WatchlistService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly accountId = computed(() => this.auth.session()?.subject ?? null);
  private readonly idsState = signal<string[]>([]);
  private readonly idsLoadedState = signal(false);
  private readonly revisionState = signal(0);
  private readonly pendingIds = new Set<string>();

  readonly ids = this.idsState.asReadonly();
  readonly revision = this.revisionState.asReadonly();

  constructor() {
    effect((onCleanup) => {
      const accountId = this.accountId();
      if (!accountId) {
        this.idsState.set([]);
        this.idsLoadedState.set(false);
        return;
      }

      this.idsState.set([]);
      this.idsLoadedState.set(false);
      const request = this.http
        .get<string[]>(`${API_ENDPOINTS.watchlist}/ids`)
        .pipe(timeout(API_REQUEST_TIMEOUT_MS))
        .subscribe({
          next: (ids) => {
            if (this.accountId() !== accountId) return;
            this.idsState.set(
              Array.isArray(ids)
                ? [...new Set(ids.filter((id): id is string => typeof id === 'string'))]
                : [],
            );
            this.idsLoadedState.set(true);
          },
          error: () => {
            if (this.accountId() !== accountId) return;
            this.toast.error('Impossible de charger votre liste. Réessayez.');
          },
        });

      onCleanup(() => request.unsubscribe());
    });
  }

  has(id: string): boolean {
    return this.ids().includes(id);
  }

  toggle(movie: MovieView): void {
    const accountId = this.accountId();
    if (!accountId) {
      this.toast.info('Connectez-vous pour gérer votre liste.');
      return;
    }
    if (!this.idsLoadedState()) {
      this.toast.info('Votre liste est en cours de chargement. Réessayez dans un instant.');
      return;
    }
    if (this.pendingIds.has(movie.id)) return;

    const wasSaved = this.has(movie.id);
    this.mutate(
      movie.id,
      accountId,
      !wasSaved,
      wasSaved,
      `${movie.title} ${wasSaved ? 'retiré de' : 'ajouté à'} votre liste.`,
    );
  }

  removeDeletedMovie(id: string): void {
    const accountId = this.accountId();
    if (!accountId || this.pendingIds.has(id)) return;
    this.mutate(id, accountId, false, false);
  }

  private mutate(
    movieId: string,
    accountId: string,
    shouldSave: boolean,
    wasSaved: boolean,
    successMessage?: string,
  ): void {
    this.pendingIds.add(movieId);
    this.setSaved(movieId, shouldSave);

    const url = `${API_ENDPOINTS.watchlist}/${encodeURIComponent(movieId)}`;
    const request = shouldSave ? this.http.put<void>(url, null) : this.http.delete<void>(url);

    request.pipe(timeout(API_REQUEST_TIMEOUT_MS)).subscribe({
      next: () => {
        this.pendingIds.delete(movieId);
        if (this.accountId() !== accountId) return;
        this.revisionState.update((revision) => revision + 1);
        if (successMessage) this.toast.success(successMessage);
      },
      error: () => {
        this.pendingIds.delete(movieId);
        if (this.accountId() !== accountId) return;
        this.setSaved(movieId, wasSaved);
        this.toast.error('Impossible de mettre à jour votre liste. Réessayez.');
      },
    });
  }

  private setSaved(id: string, saved: boolean): void {
    this.idsState.update((ids) => {
      const next = ids.filter((savedId) => savedId !== id);
      return saved ? [...next, id] : next;
    });
  }
}
