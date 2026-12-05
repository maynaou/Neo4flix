import { Movie, MovieView } from '../models/movie.model';

export function normalizeMovie(movie: Movie): MovieView {
  return {
    ...movie,
    genres: movie.genres ?? [],
    actors: movie.actors ?? [],
  };
}
