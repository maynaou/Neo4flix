import { ChangeDetectionStrategy, Component, computed, effect, inject, input } from '@angular/core';
import { catchError, of } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { RatingService } from '../../core/services/rating.service';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'nfx-movie-rating',
  imports: [IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './movie-rating.component.html',
  styleUrl: './movie-rating.component.css',
})
export class MovieRatingComponent {
  readonly movieId = input.required<string>();
  readonly showMine = input(true);
  readonly stacked = input(false);
  readonly auth = inject(AuthService);
  private readonly ratings = inject(RatingService);
  readonly stars = [1, 2, 3, 4, 5];

  readonly average = computed(() => {
    if (!this.auth.session()) return null;
    const average = this.ratings.cachedAverage(this.movieId());
    return average !== null && average > 0 ? average : null;
  });
  readonly value = computed(() => {
    const average = this.average();
    return average === null ? null : average.toFixed(1);
  });
  readonly myRating = computed(() => {
    if (!this.auth.session() || !this.showMine()) return null;
    return this.ratings.cachedMyRating(this.movieId()) ?? 0;
  });
  readonly myRatingLabel = computed(() => {
    const rating = this.myRating();
    if (!rating) return 'Vous n’avez pas noté ce film';
    return `Votre note : ${rating} étoile${rating > 1 ? 's' : ''} sur 5`;
  });

  constructor() {
    effect((onCleanup) => {
      const movieId = this.movieId();
      if (!this.auth.session() || this.ratings.cachedAverage(movieId) !== null) return;
      if (this.ratings.myRatingsLoading()) return;
      const request = this.ratings
        .loadMovieAverage(movieId)
        .pipe(catchError(() => of(null)))
        .subscribe();
      onCleanup(() => request.unsubscribe());
    });
  }
}
