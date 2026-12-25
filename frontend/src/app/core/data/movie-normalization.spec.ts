import { describe, expect, it } from 'vitest';
import { normalizeMovie } from './movie-normalization';

describe('normalizeMovie', () => {
  it('normalizes a summary into a movie view', () => {
    const movie = normalizeMovie({
      id: 'm1',
      title: 'Arrival',
      releaseYear: 2016,
      posterUrl: '/arrival.jpg',
      genres: ['Science-Fiction'],
    });

    expect(movie).toEqual({
      id: 'm1',
      title: 'Arrival',
      releaseYear: 2016,
      poster: '/arrival.jpg',
      backdrop: undefined,
      duration: undefined,
      runtimeMinutes: undefined,
      description: undefined,
      videoUrl: undefined,
      subtitleUrl: undefined,
      genres: ['Science-Fiction'],
      actors: [],
    });
  });

  it('formats runtime and includes details', () => {
    const movie = normalizeMovie({
      id: 'm2',
      title: 'Blade Runner',
      releaseYear: 1982,
      posterUrl: null,
      backdropUrl: '/backdrop.jpg',
      description: 'Replicants',
      runtimeMinutes: 117,
      genres: ['Science-Fiction'],
      actors: ['Harrison Ford'],
    });

    expect(movie.duration).toBe('1 h 57');
    expect(movie.backdrop).toBe('/backdrop.jpg');
    expect(movie.description).toBe('Replicants');
    expect(movie.actors).toEqual(['Harrison Ford']);
  });

  it('omits duration when runtime is invalid', () => {
    const movie = normalizeMovie({
      id: 'm3',
      title: 'Short',
      releaseYear: 2020,
      posterUrl: null,
      backdropUrl: null,
      description: null,
      runtimeMinutes: 0,
      genres: [],
      actors: [],
    });

    expect(movie.duration).toBeUndefined();
  });
});
