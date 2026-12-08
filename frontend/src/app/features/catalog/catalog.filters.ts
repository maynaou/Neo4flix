import { MovieView } from '../../core/models/movie.model';

interface WatchlistFilters {
  query: string;
  genre: string;
  releaseYear: string;
  sort: string;
}

type MovieComparator = (first: MovieView, second: MovieView) => number;

export function filterSavedMovies(
  movies: readonly MovieView[],
  filters: WatchlistFilters,
): MovieView[] {
  const query = normalizeSearchText(filters.query.trim());
  const year = filters.releaseYear ? Number(filters.releaseYear) : null;

  return movies
    .filter(
      (movie) =>
        (!filters.genre || movie.genres.includes(filters.genre)) &&
        (year === null || movie.releaseYear === year) &&
        matchesSearchQuery(movie, query),
    )
    .sort(getMovieComparator(filters.sort));
}

function matchesSearchQuery(movie: MovieView, query: string): boolean {
  if (!query) return true;
  const searchableText = [movie.title, movie.releaseYear, ...movie.genres, ...movie.actors].join(
    ' ',
  );
  return normalizeSearchText(searchableText).includes(query);
}

function normalizeSearchText(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
}

function getMovieComparator(sort: string): MovieComparator {
  switch (sort) {
    case 'recent':
      return (first, second) =>
        (second.releaseYear ?? 0) - (first.releaseYear ?? 0) ||
        first.title.localeCompare(second.title);
    case 'oldest':
      return (first, second) =>
        (first.releaseYear ?? 0) - (second.releaseYear ?? 0) ||
        first.title.localeCompare(second.title);
    case 'title':
      return (first, second) => first.title.localeCompare(second.title, 'fr');
    default:
      return () => 0;
  }
}
