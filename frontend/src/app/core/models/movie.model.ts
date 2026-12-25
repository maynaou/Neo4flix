export interface MovieSummary {
  id: string;
  title: string;
  releaseYear: number | null;
  posterUrl: string | null;
  genres: string[];
}

export interface MovieResponse extends MovieSummary {
  description: string | null;
  runtimeMinutes: number | null;
  backdropUrl: string | null;
  videoUrl?: string | null;
  subtitleUrl?: string | null;
  actors: string[];
}

export interface MovieWriteRequest {
  title: string;
  releaseYear: number;
  description?: string | null;
  runtimeMinutes?: number | null;
  posterUrl?: string | null;
  backdropUrl?: string | null;
  videoUrl?: string | null;
  subtitleUrl?: string | null;
  genres?: string[] | null;
  actors?: string[] | null;
}

export interface MovieView {
  id: string;
  title: string;
  releaseYear: number | null;
  poster?: string;
  backdrop?: string;
  duration?: string;
  runtimeMinutes?: number;
  description?: string;
  videoUrl?: string;
  subtitleUrl?: string;
  genres: string[];
  actors: string[];
}

export interface MoviePageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
