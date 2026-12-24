import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize, timeout } from 'rxjs';
import { MovieView } from '../../core/models/movie.model';
import { RecommendationItem } from '../../core/models/recommendation.model';
import { RecommendationService } from '../../core/services/recommendation.service';
import { ToastService } from '../../core/services/toast.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { MovieCardComponent } from '../../shared/movie-card/movie-card.component';

const PAGE_SIZE = 20;
const SKELETONS = [1, 2, 3, 4, 5];
const GENRE_OPTIONS = [
  'Action',
  'Aventure',
  'Animation',
  'Comédie',
  'Crime',
  'Documentaire',
  'Drame',
  'Familial',
  'Fantastique',
  'Guerre',
  'Histoire',
  'Horreur',
  'Musique',
  'Mystère',
  'Romance',
  'Science-fiction',
  'Thriller',
  'Western',
];

interface RecommendedMovie {
  item: RecommendationItem;
  movie: MovieView;
}

@Component({
  selector: 'nfx-recommendations-page',
  imports: [
    RouterLink,
    IconComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    MovieCardComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './recommendations.page.html',
  styleUrl: './recommendations.page.css',
})
export class RecommendationsPage {
  private readonly recommendations = inject(RecommendationService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly skeletons = SKELETONS;
  readonly genreOptions = GENRE_OPTIONS;
  readonly genre = signal('');
  readonly year = signal('');
  readonly page = signal(0);
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly items = signal<RecommendedMovie[]>([]);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly last = signal(true);
  readonly hasPreviousPage = computed(() => this.page() > 0);
  readonly hasNextPage = computed(() => !this.last());

  constructor() {
    this.load();
  }

  applyFilters(): void {
    this.page.set(0);
    this.load();
  }

  clearFilters(): void {
    this.genre.set('');
    this.year.set('');
    this.page.set(0);
    this.load();
  }

  onYearInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value.replace(/[^0-9]/g, '').slice(0, 4);
    (event.target as HTMLInputElement).value = value;
    this.year.set(value);
  }

  previousPage(): void {
    if (this.loading() || !this.hasPreviousPage()) return;
    this.page.update((value) => Math.max(0, value - 1));
    this.load();
  }

  nextPage(): void {
    if (this.loading() || !this.hasNextPage()) return;
    this.page.update((value) => value + 1);
    this.load();
  }

  reload(): void {
    this.load();
  }

  async shareList(): Promise<void> {
    const url = window.location.href;
    const text = `Mes recommandations sur Neo4flix : ${this.items()
      .slice(0, 5)
      .map((entry) => entry.item.title)
      .join(', ')}`;
    try {
      if (navigator.share) {
        await navigator.share({ title: 'Mes recommandations Neo4flix', text, url });
        return;
      }
      await navigator.clipboard.writeText(`${text} — ${url}`);
      this.toast.success('Le lien des recommandations est copié. Partagez-le avec vos amis.');
    } catch (error) {
      if (!(error instanceof DOMException && error.name === 'AbortError')) {
        this.toast.info('Vous pouvez partager le lien affiché dans la barre d’adresse.');
      }
    }
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(false);
    this.recommendations
      .getRecommendations({
        genre: this.genre(),
        year: this.year(),
        page: this.page(),
        size: PAGE_SIZE,
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        timeout(12_000),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: (response) => {
          this.items.set(response.content.map(toRecommendedMovie));
          this.totalElements.set(response.totalElements);
          this.totalPages.set(response.totalPages);
          this.last.set(response.last);
        },
        error: () => {
          this.items.set([]);
          this.error.set(true);
        },
      });
  }
}

function toRecommendedMovie(item: RecommendationItem): RecommendedMovie {
  return {
    item,
    movie: {
      id: item.id,
      title: item.title,
      releaseYear: item.releaseYear,
      poster: item.posterUrl ?? undefined,
      genres: item.genres,
      actors: [],
    },
  };
}
