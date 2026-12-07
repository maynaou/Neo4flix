import { HeroSliderComponent } from './hero-slider/hero-slider.component';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  ViewChild,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NgTemplateOutlet } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { Title } from '@angular/platform-browser';
import { map } from 'rxjs';
import { CatalogService } from '../../core/services/catalog.service';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import { WatchlistService } from '../../core/services/watchlist.service';
import { MovieWriteRequest } from '../../core/models/movie.model';
import { MovieCardComponent } from '../../shared/movie-card/movie-card.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';

import { filterMovies } from './catalog.filters';
import { GenreCardComponent } from './genres/genre-card.component';
import { genreProfiles, genreImage } from './genres/genre.data';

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
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './catalog.page.html',
  styleUrl: './catalog.page.css',
})
export class CatalogPage {
  readonly catalog = inject(CatalogService);
  readonly auth = inject(AuthService);
  readonly watchlist = inject(WatchlistService);
  private readonly toast = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly title = inject(Title);
  readonly mode = toSignal(this.route.data.pipe(map((data) => String(data['mode'] || 'explore'))), {
    initialValue: 'explore',
  });
  private readonly genreSlug = toSignal(
    this.route.paramMap.pipe(map((params) => params.get('genre'))),
  );
  readonly activeGenre = computed(() =>
    genreProfiles.find((profile) => profile.slug === this.genreSlug()),
  );
  readonly activeGenreImage = computed(() => {
    const profile = this.activeGenre();
    return profile ? genreImage(profile) : undefined;
  });
  readonly bannerFailed = signal(false);
  readonly genreCards = computed(() => {
    const available = new Set(this.catalog.genres());
    return genreProfiles.filter((profile) => available.has(profile.name));
  });
  readonly pageKey = computed(() => this.mode() + (this.genreSlug() ?? ''));
  readonly immersive = computed(() => this.mode() === 'explore' && !this.catalog.search());
  readonly genre = signal('');
  readonly year = signal('');
  readonly sort = signal('selection');
  readonly createPending = signal(false);
  @ViewChild('createMovieDialog') private createMovieDialog?: ElementRef<HTMLDialogElement>;
  readonly limit = signal(20);
  readonly pageLoading = computed(() =>
    this.mode() === 'watchlist' ? this.catalog.savedLoading() : this.catalog.loading(),
  );
  readonly pageError = computed(() =>
    this.mode() === 'watchlist'
      ? this.catalog.savedError() && !this.catalog.savedMovies().length
      : this.catalog.error(),
  );
  readonly skeletons = [1, 2, 3, 4, 5];
  readonly popularGenres = computed(() =>
    ['Science-fiction', 'Action', 'Drame', 'Animation', 'Thriller'].filter((genre) =>
      this.catalog.genres().includes(genre),
    ),
  );
  readonly featuredMovies = computed(() => {
    return this.catalog.movies().slice(0, 3);
  });
  readonly filteredMovies = computed(() =>
    this.mode() === 'watchlist'
      ? filterMovies(this.catalog.savedMovies(), {
          query: this.catalog.search(),
          genre: this.genre(),
          releaseYear: this.year(),
          sort: this.sort(),
          watchlistIds: this.watchlist.ids(),
        })
      : this.catalog.movies(),
  );
  readonly visibleMovies = computed(() =>
    this.filteredMovies().slice(0, this.mode() === 'watchlist' ? undefined : this.limit()),
  );
  constructor() {
    effect(() => {
      const mode = this.mode();
      const profile = this.activeGenre();
      if (mode === 'genre' || mode === 'genres') {
        this.genre.set(mode === 'genre' ? (profile?.name ?? '') : '');
        this.year.set('');
        this.sort.set('selection');
        this.catalog.search.set('');
        this.bannerFailed.set(false);
      }
      if (mode === 'genre' && profile) this.title.setTitle(`${profile.name} · Neo4flix`);
    });
    effect(() => {
      const filters = { genre: this.genre(), year: this.year() };
      if (this.mode() !== 'watchlist') untracked(() => this.catalog.setFilters(filters));
    });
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
    if (this.mode() === 'watchlist') this.catalog.reloadSaved();
    else this.catalog.load();
  }

  openCreateMovie(): void {
    if (this.auth.isAdmin()) this.createMovieDialog?.nativeElement.showModal();
  }

  createMovie(event: SubmitEvent): void {
    event.preventDefault();
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || !this.auth.isAdmin() || this.createPending()) return;

    const values = new FormData(form);
    const optionalText = (key: string): string | undefined => {
      const value = String(values.get(key) ?? '').trim();
      return value || undefined;
    };
    const movie: MovieWriteRequest = {
      title: String(values.get('title') ?? '').trim(),
      releaseYear: Number(values.get('releaseYear')),
      description: optionalText('description'),
      runtimeMinutes: optionalText('runtimeMinutes')
        ? Number(values.get('runtimeMinutes'))
        : undefined,
      posterUrl: optionalText('posterUrl'),
      backdropUrl: optionalText('backdropUrl'),
      genres: this.parseNames(values.get('genres')),
      actors: this.parseNames(values.get('actors')),
    };

    this.createPending.set(true);
    this.catalog.createMovie(movie).subscribe({
      next: () => {
        form.reset();
        this.createMovieDialog?.nativeElement.close();
        this.catalog.load();
        this.toast.show('Le film a été ajouté au catalogue.');
        this.createPending.set(false);
      },
      error: () => {
        this.toast.show("Impossible d'ajouter le film. Vérifiez vos droits et les informations.");
        this.createPending.set(false);
      },
    });
  }

  private parseNames(value: FormDataEntryValue | null): string[] {
    return String(value ?? '')
      .split(',')
      .map((item) => item.trim())
      .filter(Boolean);
  }
}
