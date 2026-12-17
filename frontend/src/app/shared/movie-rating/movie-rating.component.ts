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
  readonly auth = inject(AuthService);
  private readonly ratings = inject(RatingService);

  readonly average = computed(() => {
    if (!this.auth.session()) return null;
    return this.ratings.cachedAverage(this.movieId());
  });
  readonly value = computed(() => {
    const average = this.average();
    return average === null ? null : average.toFixed(1);
  });

  constructor() {
    effect((onCleanup) => {
      const movieId = this.movieId();
      if (!this.auth.session() || this.ratings.cachedAverage(movieId) !== null) return;
      const request = this.ratings
        .loadMovieAverage(movieId)
        .pipe(catchError(() => of(null)))
        .subscribe();
      onCleanup(() => request.unsubscribe());
    });
  }
}
