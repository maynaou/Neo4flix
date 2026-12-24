import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Title } from '@angular/platform-browser';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, catchError, finalize, forkJoin, of } from 'rxjs';
import { MovieView } from '../../core/models/movie.model';
import { RecommendationItem } from '../../core/models/recommendation.model';
import { MovieService } from '../../core/services/movie.service';
import { AuthService } from '../../core/services/auth.service';
import { RatingService } from '../../core/services/rating.service';
import { RecommendationService } from '../../core/services/recommendation.service';
import { WatchlistService } from '../../core/services/watchlist.service';
import { ToastService } from '../../core/services/toast.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { MovieCardComponent } from '../../shared/movie-card/movie-card.component';

@Component({
  selector: 'nfx-movie-page',
  imports: [
    RouterLink,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    MovieCardComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './movie.page.html',
  styleUrl: './movie.page.css',
})
export class MoviePage {
  readonly watchlist = inject(WatchlistService);
  readonly auth = inject(AuthService);
  private readonly movies = inject(MovieService);
  private readonly ratings = inject(RatingService);
  private readonly recommendations = inject(RecommendationService);
  private readonly toast = inject(ToastService);
  private readonly title = inject(Title);
  readonly id = input.required<string>();
  readonly movie = signal<MovieView | undefined>(undefined);
  readonly loading = signal(false);
  readonly error = signal(false);
  readonly similarMovies = signal<MovieView[]>([]);
  readonly similarLoading = signal(false);
  readonly averageRating = signal<number | null>(null);
  readonly myRating = signal(0);
  readonly ratingLoading = signal(false);
  readonly ratingSaving = signal(false);
  readonly ratingDeleting = signal(false);
  readonly hoveredStar = signal(0);
  readonly stars = [1, 2, 3, 4, 5];
  readonly displayedRating = computed(() => this.hoveredStar() || this.myRating());
  readonly ratingBusy = computed(() => this.ratingSaving() || this.ratingDeleting());
  readonly averageValue = computed(() => {
    const average = this.averageRating();
    return average !== null && average > 0 ? average.toFixed(1) : '0.0';
  });
  private readonly reloadCount = signal(0);

  constructor() {
    effect((onCleanup) => {
      const id = this.id();
      this.reloadCount();

      const request = untracked(() => this.loadMovie(id));
      onCleanup(() => request.unsubscribe());
    });

    effect((onCleanup) => {
      const id = this.id();
      const accountId = this.auth.session()?.subject ?? null;
      this.averageRating.set(null);
      this.myRating.set(0);
      this.hoveredStar.set(0);
      this.ratingLoading.set(false);
      if (!accountId) return;

      const request = untracked(() => this.loadRatings(id, accountId));
      onCleanup(() => request.unsubscribe());
    });

    effect((onCleanup) => {
      const id = this.id();
      this.reloadCount();
      const accountId = this.auth.session()?.subject ?? null;
      this.similarMovies.set([]);
      if (!accountId) {
        this.similarLoading.set(false);
        return;
      }

      const request = untracked(() => this.loadSimilarMovies(id, accountId));
      onCleanup(() => request.unsubscribe());
    });
  }

  reload(): void {
    this.reloadCount.update((value) => value + 1);
  }

  initials(name: string): string {
    return name
      .split(' ')
      .map((part) => part.charAt(0))
      .slice(0, 2)
      .join('');
  }

  async share(): Promise<void> {
    const film = this.movie();
    if (!film) return;

    const url = window.location.href;
    try {
      if (navigator.share) {
        await navigator.share({
          title: film.title,
          text: `À découvrir sur Neo4flix : ${film.title}`,
          url,
        });
        return;
      }
      await navigator.clipboard.writeText(url);
      this.toast.success('Le lien du film est copié. Partagez-le avec vos amis.');
    } catch (error) {
      if (!(error instanceof DOMException && error.name === 'AbortError'))
        this.toast.info('Vous pouvez partager le lien affiché dans la barre d’adresse.');
    }
  }

  rate(rating: number): void {
    const film = this.movie();
    if (!film || this.ratingBusy()) return;
    if (!this.auth.session()) {
      this.toast.info('Connectez-vous pour noter ce film.');
      return;
    }

    this.ratingSaving.set(true);
    this.ratings
      .rateMovie(film.id, rating)
      .pipe(finalize(() => this.ratingSaving.set(false)))
      .subscribe({
        next: (response) => {
          if (this.movie()?.id !== film.id) return;
          this.myRating.set(response.rating ?? rating);
          if (typeof response.averageRating === 'number') {
            this.averageRating.set(response.averageRating);
          }
          this.toast.success('Votre note a bien été enregistrée.');
        },
        error: () => this.toast.error('Impossible d’enregistrer votre note. Réessayez.'),
      });
  }

  removeRating(): void {
    const film = this.movie();
    if (!film || this.ratingBusy() || !this.auth.session()) return;

    this.ratingDeleting.set(true);
    this.ratings
      .deleteMyRating(film.id)
      .pipe(finalize(() => this.ratingDeleting.set(false)))
      .subscribe({
        next: () => {
          if (this.movie()?.id !== film.id) return;
          this.myRating.set(0);
          this.hoveredStar.set(0);
          this.ratings
            .getMovieAverage(film.id)
            .pipe(catchError(() => of(null)))
            .subscribe({
              next: (average) => {
                if (this.movie()?.id === film.id) this.averageRating.set(average);
              },
            });
          this.toast.success('Votre note a été supprimée.');
        },
        error: () => this.toast.error('Impossible de supprimer votre note. Réessayez.'),
      });
  }

  private loadRatings(movieId: string, accountId: string): Subscription {
    this.ratingLoading.set(true);
    return forkJoin({
      average: this.ratings.getMovieAverage(movieId).pipe(catchError(() => of(null))),
      mine: this.ratings.getMyRating(movieId).pipe(catchError(() => of(null))),
    })
      .pipe(
        finalize(() => {
          if (this.id() === movieId && this.auth.session()?.subject === accountId) {
            this.ratingLoading.set(false);
          }
        }),
      )
      .subscribe({
        next: ({ average, mine }) => {
          if (this.id() !== movieId || this.auth.session()?.subject !== accountId) return;
          this.averageRating.set(average);
          this.myRating.set(mine ?? 0);
        },
      });
  }

  private loadSimilarMovies(movieId: string, accountId: string): Subscription {
    this.similarLoading.set(true);
    return this.recommendations
      .getSimilarMovies(movieId, 0, 6)
      .pipe(
        finalize(() => {
          if (this.id() === movieId && this.auth.session()?.subject === accountId) {
            this.similarLoading.set(false);
          }
        }),
      )
      .subscribe({
        next: (page) => {
          if (this.id() !== movieId || this.auth.session()?.subject !== accountId) return;
          this.similarMovies.set(page.content.map(toMovieView));
        },
        error: () => {
          if (this.id() !== movieId || this.auth.session()?.subject !== accountId) return;
          this.similarMovies.set([]);
        },
      });
  }

  private loadMovie(id: string): Subscription {
    this.loading.set(true);
    this.error.set(false);
    this.movie.set(undefined);

    return this.movies
      .getMovie(id)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (movie) => {
          this.movie.set(movie);
          this.title.setTitle(`${movie.title} · Neo4flix`);
        },
        error: (error: unknown) => {
          this.error.set(!(error instanceof HttpErrorResponse && error.status === 404));
        },
      });
  }
}

function toMovieView(item: RecommendationItem): MovieView {
  return {
    id: item.id,
    title: item.title,
    releaseYear: item.releaseYear,
    poster: item.posterUrl ?? undefined,
    genres: item.genres,
    actors: [],
  };
}
