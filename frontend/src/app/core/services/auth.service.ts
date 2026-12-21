import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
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

import { AuthTokens, AuthSession, RegisterRequest } from '../models/auth.model';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly state = signal<AuthSession | null>(this.readSession());
  readonly session = this.state.asReadonly();
  readonly isAdmin = computed(
    () => this.session()?.scope.split(/\s+/).includes('ROLE_ADMIN') ?? false,
  );
  private refreshRequest?: Observable<AuthTokens>;
  private timer?: ReturnType<typeof setTimeout>;

  constructor() {
    this.scheduleRefresh();
  }

  login(identifier: string, password: string, twoFactorCode?: string): Observable<void> {
    return this.http
      .post<AuthTokens>(API_ENDPOINTS.login, {
        identifier,
        password,
        ...(twoFactorCode ? { twoFactorCode } : {}),
      })
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        tap((tokens) => this.setSession(tokens)),
        map(() => undefined),
      );
  }

  register(request: RegisterRequest): Observable<void> {
    return this.http
      .post<void>(API_ENDPOINTS.register, request)
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  refresh(): Observable<AuthTokens> {
    if (this.refreshRequest) return this.refreshRequest;
    const session = this.session();
    if (!session) return throwError(() => new Error('No active session'));
    this.refreshRequest = this.http
      .post<AuthTokens>(`${API_ENDPOINTS.refresh}/${encodeURIComponent(session.refreshToken)}`, {})
      .pipe(
        timeout(API_REQUEST_TIMEOUT_MS),
        tap((tokens) => {
          if (this.session()?.refreshToken === session.refreshToken) this.setSession(tokens);
        }),
        catchError((error) => {
          this.clearSession();
          return throwError(() => error);
        }),
        finalize(() => {
          this.refreshRequest = undefined;
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    return this.refreshRequest;
  }

  logout(): Observable<void> {
    const refreshToken = this.session()?.refreshToken;
    this.clearSession();
    if (!refreshToken) return of(undefined);
    return this.http
      .post<void>(API_ENDPOINTS.logout, { refreshToken })
      .pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  clearSession(): void {
    clearTimeout(this.timer);
    this.state.set(null);
    try {
      sessionStorage.removeItem('neo4flix.session');
    } catch {
      /* Session remains in memory. */
    }
  }

  private setSession(tokens: AuthTokens): void {
    const payload = this.decodeToken(tokens.accessToken);
    const session = {
      ...tokens,
      subject: payload.sub,
      scope: payload.scope,
      expiresAt: payload.exp * 1000,
    };
    this.state.set(session);
    try {
      sessionStorage.setItem('neo4flix.session', JSON.stringify(session));
    } catch {
      /* Session remains in memory. */
    }
    this.scheduleRefresh();
  }

  private readSession(): AuthSession | null {
    try {
      const stored = sessionStorage.getItem('neo4flix.session');
      if (!stored) return null;
      const session = JSON.parse(stored) as AuthSession;
      if (typeof session.accessToken !== 'string' || typeof session.refreshToken !== 'string')
        return null;
      const payload = this.decodeToken(session.accessToken);
      return {
        accessToken: session.accessToken,
        refreshToken: session.refreshToken,
        subject: payload.sub,
        scope: payload.scope,
        expiresAt: payload.exp * 1000,
      };
    } catch {
      return null;
    }
  }

  private decodeToken(token: string): { sub: string; exp: number; scope: string } {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))) as {
      sub: string;
      exp: number;
      scope: string;
    };
    if (
      typeof payload.sub !== 'string' ||
      typeof payload.exp !== 'number' ||
      typeof payload.scope !== 'string'
    )
      throw new Error('Invalid session');
    return payload;
  }

  private scheduleRefresh(): void {
    clearTimeout(this.timer);
    const session = this.session();
    if (session)
      this.timer = setTimeout(
        () => this.refresh().subscribe({ error: () => undefined }),
        Math.max(0, session.expiresAt - Date.now() - 15000),
      );
  }
}
