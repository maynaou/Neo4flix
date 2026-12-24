import { environment } from '../../environments/environment';

export const API_BASE_URL = environment.apiUrl.replace(/\/$/, '');

export const API_ENDPOINTS = {
  movies: `${API_BASE_URL}/api/movie`,
  movieSearch: `${API_BASE_URL}/api/movie/search`,
  login: `${API_BASE_URL}/api/auth/login`,
  register: `${API_BASE_URL}/api/auth/register`,
  refresh: `${API_BASE_URL}/api/auth/refresh`,
  logout: `${API_BASE_URL}/api/auth/logout`,
  me: `${API_BASE_URL}/api/me`,
  twoFactor: `${API_BASE_URL}/api/me/2fa`,
  watchlist: `${API_BASE_URL}/api/me/watchlist`,
  rating: `${API_BASE_URL}/api/rating`,
  recommendation: `${API_BASE_URL}/api/recommendation`,
} as const;

export const API_REQUEST_TIMEOUT_MS = 12_000;
