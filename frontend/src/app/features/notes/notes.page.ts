import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { MovieView } from '../../core/models/movie.model';
import { CatalogService } from '../../core/services/catalog.service';
import { MovieService } from '../../core/services/movie.service';
import { RatingService } from '../../core/services/rating.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { MovieCardComponent } from '../../shared/movie-card/movie-card.component';

interface RatedMovie {
  movie: MovieView;
  rating: number;
}

const STAR_OPTIONS = [5, 4, 3, 2, 1];
const SKELETONS = [1, 2, 3, 4, 5];

@Component({
  selector: 'nfx-notes-page',
  imports: [
    RouterLink,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    MovieCardComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './notes.page.html',
  styleUrl: './notes.page.css',
})
export class NotesPage {
  readonly catalog = inject(CatalogService);
  readonly ratings = inject(RatingService);
  private readonly movies = inject(MovieService);
  readonly starOptions = STAR_OPTIONS;
  readonly skeletons = SKELETONS;
  readonly starFilter = signal('');
  private readonly items = signal<RatedMovie[]>([]);
  private readonly detailsLoading = signal(false);
  private readonly detailsError = signal(false);

  readonly loading = computed(() => this.ratings.myRatingsLoading() || this.detailsLoading());
  readonly error = computed(
    () =>
      !this.loading() &&
      (this.ratings.myRatingsError() || this.detailsError()) &&
      !this.items().length,
  );
  readonly visibleMovies = computed(() => {
    const query = normalizeSearchText(this.catalog.search().trim());
    const star = this.starFilter() ? Number(this.starFilter()) : null;
    return this.items().filter(({ movie, rating }) => {
      if (star !== null && rating !== star) return false;
      if (!query) return true;
      const searchableText = [
        movie.title,
        movie.releaseYear,
        ...movie.genres,
        ...movie.actors,
      ].join(' ');
      return normalizeSearchText(searchableText).includes(query);
    });
  });
  readonly totalCount = computed(() => this.items().length);

  constructor() {
    effect((onCleanup) => {
      const entries = [...this.ratings.myRatings().values()];
      if (!entries.length) {
        this.items.set([]);
        this.detailsLoading.set(false);
        this.detailsError.set(false);
        return;
      }

      this.detailsLoading.set(true);
      this.detailsError.set(false);
      const request = forkJoin(
        entries.map((entry) =>
          this.movies.getMovie(entry.movieId).pipe(
            map((movie) => ({ movie, rating: entry.rating })),
            catchError(() => of(null)),
          ),
        ),
      ).subscribe({
        next: (results) => {
          const items = results.filter((item): item is RatedMovie => item !== null);
          this.items.set(items);
          this.detailsError.set(items.length === 0);
          this.detailsLoading.set(false);
        },
        error: () => {
          this.detailsError.set(true);
          this.detailsLoading.set(false);
        },
      });
      onCleanup(() => request.unsubscribe());
    });
  }

  onSearch(event: Event): void {
    this.catalog.search.set((event.target as HTMLInputElement).value);
  }

  clearFilters(): void {
    this.starFilter.set('');
    this.catalog.search.set('');
  }

  retry(): void {
    this.ratings.reloadMyRatings();
  }
}

function normalizeSearchText(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
}
