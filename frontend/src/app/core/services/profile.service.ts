import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { timeout } from 'rxjs';
import { API_ENDPOINTS, API_REQUEST_TIMEOUT_MS } from '../api.config';
import { Profile, UpdateProfileRequest } from '../models/profile.model';

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);

  getProfile() {
    return this.http.get<Profile>(API_ENDPOINTS.me).pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  updateProfile(request: UpdateProfileRequest) {
    return this.http.put<Profile>(API_ENDPOINTS.me, request).pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }

  deleteProfile() {
    return this.http.delete<void>(API_ENDPOINTS.me).pipe(timeout(API_REQUEST_TIMEOUT_MS));
  }
}
