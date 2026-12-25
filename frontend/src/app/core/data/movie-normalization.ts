import { MovieResponse, MovieSummary, MovieView } from '../models/movie.model';

export function normalizeMovie(movie: MovieSummary | MovieResponse): MovieView {
  const details = 'actors' in movie ? movie : undefined;
  const runtimeMinutes = details?.runtimeMinutes;
  const duration =
    runtimeMinutes && runtimeMinutes > 0
      ? `${Math.floor(runtimeMinutes / 60)} h ${String(runtimeMinutes % 60).padStart(2, '0')}`
      : undefined;

  return {
    id: movie.id,
    title: movie.title,
    releaseYear: movie.releaseYear,
    runtimeMinutes: runtimeMinutes ?? undefined,
    genres: movie.genres ?? [],
    actors: details?.actors ?? [],
    description: details?.description ?? undefined,
    poster: movie.posterUrl ?? undefined,
    backdrop: details?.backdropUrl ?? undefined,
    videoUrl: details?.videoUrl ?? undefined,
    subtitleUrl: details?.subtitleUrl ?? undefined,
    duration,
  };
}
