import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  ViewChild,
  afterRenderEffect,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink } from '@angular/router';
import { MovieView } from '../../core/models/movie.model';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { MovieService } from '../../core/services/movie.service';
import { RecommendationItem } from '../../core/models/recommendation.model';
import { RecommendationService } from '../../core/services/recommendation.service';
import { WatchlistService } from '../../core/services/watchlist.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';
import { MovieCardComponent } from '../../shared/movie-card/movie-card.component';
import { filterSavedMovies } from './catalog.filters';
import { GenreCardComponent } from './genres/genre-card.component';
import { genreImage, genreProfiles } from './genres/genre.data';
import { HeroSliderComponent } from './hero-slider/hero-slider.component';
import { MovieAdminComponent } from './movie-admin/movie-admin.component';

type CatalogMode = 'explore' | 'watchlist' | 'genres' | 'genre';

const PAGE_INTROS = {
  explore: {
    eyebrow: 'VOTRE DOSE DE CINÉMA',
    title: 'Une histoire vous attend',
    description: 'Les grands classiques. Les belles surprises. Votre prochain coup de cœur.',
  },
  watchlist: {
    eyebrow: 'VOS PROCHAINES SÉANCES',
    title: 'Votre liste, vos envies',
    description: 'Vos films enregistrés sur cet appareil, prêts pour la prochaine soirée.',
  },
  genres: {
    eyebrow: 'À CHAQUE ENVIE, SON UNIVERS',
    title: 'Quel est votre univers ?',
    description: 'Un peu d’adrénaline, un autre monde, ou une belle émotion.',
  },
};

const POPULAR_GENRES = ['Science-fiction', 'Action', 'Drame', 'Animation', 'Thriller'];
const WATCHLIST_PAGE_SIZE = 20;

@Component({
  selector: 'nfx-catalog-page',
  imports: [
    NgTemplateOutlet,
    RouterLink,
    MovieCardComponent,
    IconComponent,
    HeroSliderComponent,
    PageMotionDirective,
    ScrollRevealDirective,
    GenreCardComponent,
    MovieAdminComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './catalog.page.html',
  styleUrl: './catalog.page.css',
})
export class CatalogPage {
  readonly catalog = inject(CatalogService);
  readonly auth = inject(AuthService);
  private readonly movies = inject(MovieService);
  private readonly recommendations = inject(RecommendationService);
  private readonly watchlist = inject(WatchlistService);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  private readonly firstMovieItem = viewChild<ElementRef<HTMLDivElement>>('catalogMovieItem');
  @ViewChild('catalogHeadingElement')
  private catalogHeadingElement?: ElementRef<HTMLHeadingElement>;

  readonly mode = input.required<CatalogMode>();
  readonly routeGenre = input<string>(undefined, { alias: 'genre' });
  private readonly genreSlug = computed(() =>
    this.mode() === 'genre' ? this.routeGenre() : undefined,
  );
  readonly pageKey = computed(() => this.mode() + (this.genreSlug() ?? ''));
  readonly immersive = computed(() => this.mode() === 'explore' && !this.catalog.search());
  readonly isWatchlist = computed(() => this.mode() === 'watchlist');
  readonly emptyWatchlist = computed(() => this.isWatchlist() && !this.watchlist.ids().length);

  readonly genre = signal('');
  readonly year = signal('');
  readonly sort = signal('selection');
  private readonly watchlistPageState = signal(1);
  readonly bannerFailed = signal(false);
  readonly skeletons = [1, 2, 3, 4, 5];

  readonly activeGenre = computed(() =>
    genreProfiles.find((profile) => profile.slug === this.genreSlug()),
  );
  readonly activeGenreImage = computed(() => {
    const genre = this.activeGenre();
    return genre ? genreImage(genre) : undefined;
  });
  readonly genreCards = computed(() => {
    const availableGenres = new Set(this.catalog.genres());
    return genreProfiles.filter((profile) => availableGenres.has(profile.name));
  });
  readonly popularGenres = computed(() =>
    POPULAR_GENRES.filter((genre) => this.catalog.genres().includes(genre)),
  );
  readonly personalRecommendations = signal<MovieView[]>([]);
  readonly hasPersonalRecommendations = computed(() => this.personalRecommendations().length > 0);
  readonly featuredMovies = computed(() =>
    this.hasPersonalRecommendations()
      ? this.personalRecommendations()
      : this.catalog.movies().slice(0, 3),
  );
  readonly filteredWatchlistMovies = computed(() =>
    filterSavedMovies(this.movies.savedMovies(), {
      query: this.catalog.search(),
      genre: this.genre(),
      releaseYear: this.year(),
      sort: this.sort(),
    }),
  );
  readonly watchlistTotalPages = computed(() =>
    Math.ceil(this.filteredWatchlistMovies().length / WATCHLIST_PAGE_SIZE),
  );
  readonly watchlistPage = computed(() =>
    Math.min(this.watchlistPageState(), Math.max(this.watchlistTotalPages(), 1)),
  );
  readonly visibleMovies = computed(() => {
    if (!this.isWatchlist()) return this.catalog.movies();

    const firstMovie = (this.watchlistPage() - 1) * WATCHLIST_PAGE_SIZE;
    return this.filteredWatchlistMovies().slice(firstMovie, firstMovie + WATCHLIST_PAGE_SIZE);
  });
  readonly resultCount = computed(() =>
    this.isWatchlist() ? this.filteredWatchlistMovies().length : this.visibleMovies().length,
  );
  readonly currentPage = computed(() =>
    this.isWatchlist() ? this.watchlistPage() : this.catalog.page(),
  );
  readonly totalPages = computed(() =>
    this.isWatchlist() ? this.watchlistTotalPages() : this.catalog.totalPages(),
  );
  readonly hasPreviousPage = computed(() =>
    this.isWatchlist() ? this.watchlistPage() > 1 : this.catalog.hasPreviousPage(),
  );
  readonly hasNextPage = computed(() =>
    this.isWatchlist()
      ? this.watchlistPage() < this.watchlistTotalPages()
      : this.catalog.hasNextPage(),
  );
  readonly showPagination = computed(() =>
    this.isWatchlist()
      ? this.watchlistTotalPages() > 1
      : this.catalog.hasPreviousPage() || this.catalog.hasNextPage(),
  );
  readonly pageLoading = computed(() =>
    this.isWatchlist() ? this.movies.savedLoading() : this.catalog.loading(),
  );
  readonly pageError = computed(() => {
    if (!this.isWatchlist()) return this.catalog.error();
    return this.movies.savedError() && !this.movies.savedMovies().length;
  });

  readonly intro = computed(() => {
    const mode = this.mode();
    return mode === 'genre' ? null : PAGE_INTROS[mode];
  });
  readonly introCount = computed(() => {
    if (this.mode() === 'genres') {
      const count = this.genreCards().length;
      return count ? `${count} univers à explorer` : '';
    }
    if (this.pageLoading() || this.pageError()) return '';
    return this.isWatchlist()
      ? `${this.watchlist.ids().length} film(s) dans votre liste`
      : `${this.catalog.movies().length} films à explorer`;
  });
  readonly catalogHeading = computed(() => {
    if (this.isWatchlist()) {
      return { kicker: 'GARDÉS POUR PLUS TARD', title: 'À regarder bientôt' };
    }
    if (this.catalog.search()) {
      return { kicker: 'EXPLORER LE CATALOGUE', title: 'Votre recherche' };
    }
    return { kicker: 'BIEN CHOISIR, C’EST DÉJÀ VOYAGER', title: 'À découvrir ce soir' };
  });

  constructor() {
    effect((onCleanup) => {
      const userId = this.auth.session()?.subject;
      if (!userId) {
        this.personalRecommendations.set([]);
        return;
      }

      const request = this.recommendations
        .getRecommendations({ genre: '', year: '', page: 0, size: 3 })
        .subscribe({
          next: (page) => {
            this.personalRecommendations.set(
              page.content.slice(0, 3).map((item) => this.toMovie(item)),
            );
          },
          error: () => this.personalRecommendations.set([]),
        });

      onCleanup(() => request.unsubscribe());
    });

    effect(() => {
      const mode = this.mode();
      if (mode !== 'genre' && mode !== 'genres') return;

      this.resetFilters();
      this.sort.set('selection');
      this.bannerFailed.set(false);
      const genre = this.activeGenre();
      if (mode === 'genre' && genre) this.title.setTitle(`${genre.name} · Neo4flix`);
    });
    effect(() => {
      if (!this.isWatchlist()) this.catalog.setFilters({ genre: this.genre(), year: this.year() });
    });
    effect(() => {
      if (!this.isWatchlist()) return;

      this.catalog.search();
      this.genre();
      this.year();
      this.sort();
      this.watchlistPageState.set(1);
    });
    afterRenderEffect({ write: () => this.revealCreatedMovie() });
  }

  private toMovie(item: RecommendationItem): MovieView {
    const cached = this.movies.cachedMovie(item.id);
    return {
      id: item.id,
      title: item.title,
      releaseYear: item.releaseYear,
      poster: item.posterUrl ?? cached?.poster,
      backdrop: cached?.backdrop,
      duration: cached?.duration,
      runtimeMinutes: cached?.runtimeMinutes,
      description: cached?.description,
      genres: item.genres,
      actors: cached?.actors ?? [],
    };
  }

  selectValue(event: Event): string {
    return (event.target as HTMLSelectElement).value;
  }

  resetFilters(): void {
    this.genre.set(this.mode() === 'genre' ? (this.activeGenre()?.name ?? '') : '');
    this.year.set('');
    this.catalog.search.set('');
  }

  retry(): void {
    if (this.isWatchlist()) this.movies.reloadSaved();
    else this.catalog.reload();
  }

  previousPage(): void {
    if (!this.hasPreviousPage() || this.pageLoading()) return;
    if (this.isWatchlist()) this.watchlistPageState.set(this.watchlistPage() - 1);
    else this.catalog.previousPage();
  }

  nextPage(): void {
    if (!this.hasNextPage() || this.pageLoading()) return;
    if (this.isWatchlist()) this.watchlistPageState.set(this.watchlistPage() + 1);
    else this.catalog.nextPage();
  }

  async showCreatedMovie(movieId: string): Promise<void> {
    if (this.mode() === 'explore') {
      this.resetFilters();
    } else {
      const navigated = await this.router.navigate(['/']);
      if (!navigated) return;
    }
    this.catalog.showCreatedMovie(movieId);
  }

  focusCatalogHeading(): void {
    this.catalogHeadingElement?.nativeElement.focus();
  }

  private revealCreatedMovie(): void {
    const movieId = this.catalog.createdMovieToReveal();
    const item = this.firstMovieItem()?.nativeElement;
    if (!movieId || this.mode() !== 'explore' || this.visibleMovies()[0]?.id !== movieId || !item) {
      return;
    }

    item.querySelector('a')?.focus({ preventScroll: true });
    item.scrollIntoView({ block: 'nearest', behavior: 'instant' });
    this.catalog.markCreatedMovieVisible();
  }
}
