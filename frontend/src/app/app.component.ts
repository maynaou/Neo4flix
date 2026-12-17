import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  ViewChild,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { CatalogService } from './core/services/catalog.service';
import { AuthService } from './core/services/auth.service';
import { ProfileService } from './core/services/profile.service';
import { WatchlistService } from './core/services/watchlist.service';
import { ToastService } from './core/services/toast.service';
import { IconComponent } from './shared/icon/icon.component';
import { SidebarMotionDirective } from './shared/sidebar/sidebar-motion.directive';
import { PageTransitionComponent } from './shared/page-transition/page-transition.component';

@Component({
  selector: 'nfx-root',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    IconComponent,
    SidebarMotionDirective,
    PageTransitionComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.component.html',
})
export class AppComponent {
  readonly catalog = inject(CatalogService);
  readonly auth = inject(AuthService);
  readonly profiles = inject(ProfileService);
  readonly watchlist = inject(WatchlistService);
  readonly toast = inject(ToastService);
  readonly sidebarCollapsed = signal(this.readSidebarPreference());
  readonly username = computed(() => this.profiles.profile()?.username?.trim() || 'Compte');
  readonly avatarInitial = computed(() => this.username().charAt(0).toUpperCase() || 'N');
  private readonly router = inject(Router);
  @ViewChild('searchInput') private searchInput?: ElementRef<HTMLInputElement>;

  constructor() {
    effect(() => {
      if (this.auth.session()) {
        untracked(() => {
          this.profiles.getProfile().subscribe({ error: () => undefined });
        });
      } else {
        this.profiles.clear();
      }
    });
  }

  onSearch(event: Event): void {
    this.catalog.search.set((event.target as HTMLInputElement).value);
  }
  submitSearch(event: Event): void {
    event.preventDefault();
    void this.router.navigate(['/'], { fragment: 'catalogue' });
  }
  logout(): void {
    const request = this.auth.logout();
    void this.router.navigate(['/connexion']);
    request.subscribe({
      next: () => this.toast.success('Vous êtes déconnecté. À bientôt au cinéma.'),
      error: () =>
        this.toast.error(
          'Votre session locale est fermée, mais la déconnexion du serveur a échoué.',
        ),
    });
  }

  toggleSidebar(): void {
    this.sidebarCollapsed.update((collapsed) => !collapsed);
    try {
      localStorage.setItem('neo4flix.sidebar.collapsed', String(this.sidebarCollapsed()));
    } catch {
      // The preference remains available for the current session.
    }
  }

  private readSidebarPreference(): boolean {
    try {
      return localStorage.getItem('neo4flix.sidebar.collapsed') === 'true';
    } catch {
      return false;
    }
  }

  @HostListener('document:keydown', ['$event'])
  focusSearch(event: KeyboardEvent): void {
    if (!event.isComposing && (event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
      event.preventDefault();
      this.searchInput?.nativeElement.focus();
    }
  }
}
