import { describe, expect, it } from 'vitest';
import { MovieView } from '../../core/models/movie.model';
import { filterSavedMovies } from './catalog.filters';

const movies: MovieView[] = [
  {
    id: '1',
    title: 'Arrival',
    releaseYear: 2016,
    genres: ['Science-Fiction', 'Drame'],
    actors: ['Amy Adams'],
  },
  {
    id: '2',
    title: 'Blade Runner',
    releaseYear: 1982,
    genres: ['Science-Fiction'],
    actors: ['Harrison Ford'],
  },
];

describe('filterSavedMovies', () => {
  it('combines text, genre and year filters', () => {
    const result = filterSavedMovies(movies, {
      query: 'adams',
      genre: 'Drame',
      releaseYear: '2016',
      sort: 'default',
    });

    expect(result.map((movie) => movie.id)).toEqual(['1']);
  });

  it('matches search text without accents', () => {
    const result = filterSavedMovies(movies, {
      query: 'science',
      genre: '',
      releaseYear: '',
      sort: 'default',
    });

    expect(result.map((movie) => movie.id)).toEqual(['1', '2']);
  });

  it('sorts saved movies by newest and oldest release year', () => {
    const newest = filterSavedMovies(movies, {
      query: '',
      genre: '',
      releaseYear: '',
      sort: 'recent',
    });
    const oldest = filterSavedMovies(movies, {
      query: '',
      genre: '',
      releaseYear: '',
      sort: 'oldest',
    });

    expect(newest.map((movie) => movie.id)).toEqual(['1', '2']);
    expect(oldest.map((movie) => movie.id)).toEqual(['2', '1']);
  });
});
