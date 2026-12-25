import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  ChangeDetectorRef,
  Component,
  DestroyRef,
  ElementRef,
  ViewChild,
  computed,
  inject,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { MovieView, MovieWriteRequest } from '../../../core/models/movie.model';
import { AuthService } from '../../../core/services/auth.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { MovieService } from '../../../core/services/movie.service';
import { ToastService } from '../../../core/services/toast.service';
import { IconComponent } from '../../../shared/icon/icon.component';

@Component({
  selector: 'nfx-movie-admin',
  imports: [IconComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './movie-admin.component.html',
  styleUrl: './movie-admin.component.css',
})
export class MovieAdminComponent {
  readonly auth = inject(AuthService);
  private readonly catalog = inject(CatalogService);
  private readonly movies = inject(MovieService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly changeDetector = inject(ChangeDetectorRef);

  @ViewChild('editorDialog') private editorDialog?: ElementRef<HTMLDialogElement>;
  @ViewChild('editorForm') private editorForm?: ElementRef<HTMLFormElement>;
  @ViewChild('deleteDialog') private deleteDialog?: ElementRef<HTMLDialogElement>;

  readonly editingMovie = signal<MovieView | null>(null);
  readonly loadingEditId = signal<string | null>(null);
  readonly saving = signal(false);
  readonly movieToDelete = signal<MovieView | null>(null);
  readonly deletingId = signal<string | null>(null);
  readonly dialogError = signal('');
  readonly busy = computed(() => this.saving() || !!this.loadingEditId() || !!this.deletingId());
  readonly saveLabel = computed(() => {
    const editing = this.editingMovie();
    if (this.saving()) return editing ? 'Enregistrement…' : 'Ajout en cours…';
    return editing ? 'Enregistrer' : 'Ajouter le film';
  });
  readonly created = output<string>();
  readonly completed = output<void>();

  openCreate(): void {
    if (!this.busy()) this.openEditor(null);
  }

  openEdit(movie: MovieView): void {
    if (!this.auth.isAdmin() || this.busy()) return;

    this.loadingEditId.set(movie.id);
    this.movies
      .getMovie(movie.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loadingEditId.set(null)),
      )
      .subscribe({
        next: (details) => this.openEditor(details),
        error: () =>
          this.toast.error('Impossible de charger les détails du film pour le modifier.'),
      });
  }

  closeEditor(): void {
    this.editorDialog?.nativeElement.close();
  }

  resetEditor(): void {
    this.editorForm?.nativeElement.reset();
    this.editingMovie.set(null);
  }

  saveMovie(event: SubmitEvent): void {
    event.preventDefault();
    const form = event.currentTarget;
    if (!(form instanceof HTMLFormElement) || !this.auth.isAdmin() || this.saving()) return;

    const movie = readMovieForm(form);
    const editing = this.editingMovie();
    const request = editing
      ? this.movies.updateMovie(editing.id, movie)
      : this.movies.createMovie(movie);

    this.dialogError.set('');
    this.saving.set(true);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (savedMovie) => {
        this.closeEditor();
        if (editing) {
          this.catalog.reload();
          this.completed.emit();
        } else {
          this.created.emit(savedMovie.id);
        }
        this.toast.success(
          editing ? 'Le film a été modifié.' : 'Le film a été ajouté au catalogue.',
        );
      },
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 409) {
          this.dialogError.set('Un film porte déjà ce titre pour cette année de sortie.');
        } else {
          this.dialogError.set('L’enregistrement a échoué. Vérifiez les champs et réessayez.');
        }
      },
    });
  }

  openDelete(movie: MovieView): void {
    if (!this.auth.isAdmin() || this.busy()) return;
    this.dialogError.set('');
    this.movieToDelete.set(movie);
    this.showDialog(this.deleteDialog?.nativeElement);
  }

  closeDelete(): void {
    this.deleteDialog?.nativeElement.close();
  }

  preventCloseWhilePending(event: Event): void {
    if (this.saving() || this.deletingId()) event.preventDefault();
  }

  confirmDelete(): void {
    const movie = this.movieToDelete();
    if (!movie || !this.auth.isAdmin() || this.deletingId()) return;

    this.dialogError.set('');
    this.deletingId.set(movie.id);
    this.movies
      .deleteMovie(movie.id)
      .pipe(finalize(() => this.deletingId.set(null)))
      .subscribe({
        next: () => {
          this.closeDelete();
          this.catalog.removeMovie(movie.id);
          this.catalog.reload();
          this.completed.emit();
          this.toast.success('Le film a été supprimé du catalogue.');
        },
        error: () => this.dialogError.set('La suppression a échoué. Vous pouvez réessayer.'),
      });
  }

  private openEditor(movie: MovieView | null): void {
    if (!this.auth.isAdmin()) return;
    this.dialogError.set('');
    this.editingMovie.set(movie);
    this.showDialog(this.editorDialog?.nativeElement);
  }

  private showDialog(dialog: HTMLDialogElement | undefined): void {
    if (!dialog || dialog.open) return;
    this.changeDetector.detectChanges();
    dialog.showModal();
  }
}

function readMovieForm(form: HTMLFormElement): MovieWriteRequest {
  const values = new FormData(form);
  const text = (field: string) => String(values.get(field) ?? '').trim();
  const runtimeMinutes = text('runtimeMinutes');

  return {
    title: text('title'),
    releaseYear: Number(text('releaseYear')),
    description: text('description') || undefined,
    runtimeMinutes: runtimeMinutes ? Number(runtimeMinutes) : undefined,
    posterUrl: text('posterUrl') || undefined,
    backdropUrl: text('backdropUrl') || undefined,
    videoUrl: text('videoUrl') || undefined,
    subtitleUrl: text('subtitleUrl') || undefined,
    genres: parseNames(text('genres')),
    actors: parseNames(text('actors')),
  };
}

function parseNames(value: string): string[] {
  return value
    .split(',')
    .map((name) => name.trim())
    .filter(Boolean);
}
