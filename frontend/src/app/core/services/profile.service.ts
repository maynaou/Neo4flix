import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, finalize, of, shareReplay, tap, timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { Profile, UpdateProfileRequest } from '../models/profile.model';

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);
  private readonly profileState = signal<Profile | null>(null);
  private pendingRequest?: Observable<Profile>;

  readonly profile = this.profileState.asReadonly();

  getProfile(): Observable<Profile> {
    const cached = this.profileState();
    if (cached) return of(cached);
    if (this.pendingRequest) return this.pendingRequest;

    this.pendingRequest = this.http.get<Profile>(API_ENDPOINTS.me).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap((profile) => this.profileState.set(profile)),
      finalize(() => {
        this.pendingRequest = undefined;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.pendingRequest;
  }

  updateProfile(request: UpdateProfileRequest) {
    return this.http.put<Profile>(API_ENDPOINTS.me, request).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap((profile) => this.profileState.set(profile)),
    );
  }

  deleteProfile() {
    return this.http.delete<void>(API_ENDPOINTS.me).pipe(
      timeout(API_REQUEST_TIMEOUT_MS),
      tap(() => this.profileState.set(null)),
    );
  }

  clear(): void {
    this.profileState.set(null);
  }
}
