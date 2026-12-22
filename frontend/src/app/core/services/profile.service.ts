import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, finalize, of, shareReplay, tap, timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { Profile, TwoFactorSetup, TwoFactorStatus, UpdateProfileRequest } from '../models/profile.model';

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

  setupTwoFactor() {
    return this.http
      .post<TwoFactorSetup>(`${API_ENDPOINTS.twoFactor}/setup`, {})
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  enableTwoFactor(code: string) {
    return this.http
      .post<TwoFactorStatus>(`${API_ENDPOINTS.twoFactor}/enable`, { code })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        tap((status) => this.updateTwoFactorState(status)),
      );
  }

  disableTwoFactor(code: string) {
    return this.http
      .post<TwoFactorStatus>(`${API_ENDPOINTS.twoFactor}/disable`, { code })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        tap((status) => this.updateTwoFactorState(status)),
      );
  }

  clear(): void {
    this.profileState.set(null);
  }

  private updateTwoFactorState(status: TwoFactorStatus): void {
    const profile = this.profileState();
    if (profile) this.profileState.set({ ...profile, twoFactorEnabled: status.enabled });
  }
}
