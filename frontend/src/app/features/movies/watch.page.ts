import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  ViewChild,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Title } from '@angular/platform-browser';
import { Subscription, catchError, finalize, of } from 'rxjs';
import { MovieView } from '../../core/models/movie.model';
import { MovieService } from '../../core/services/movie.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { PageMotionDirective, ScrollRevealDirective } from '../../shared/motion.directives';

const PLAYBACK_RATES = [0.75, 1, 1.25, 1.5];

@Component({
  selector: 'nfx-watch-page',
  imports: [RouterLink, IconComponent, PageMotionDirective, ScrollRevealDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './watch.page.html',
  styleUrl: './watch.page.css',
})
export class WatchPage {
  private readonly movies = inject(MovieService);
  private readonly title = inject(Title);
  private readonly destroyRef = inject(DestroyRef);

  readonly id = input.required<string>();
  readonly movie = signal<MovieView | undefined>(undefined);
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly videoError = signal(false);
  readonly subtitlesEnabled = signal(true);
  readonly playbackRate = signal(1);
  readonly playbackRates = PLAYBACK_RATES;
  readonly isPlaying = signal(false);
  readonly isFullscreen = signal(false);

  @ViewChild('player') private player?: ElementRef<HTMLVideoElement>;
  @ViewChild('playerShell') private playerShell?: ElementRef<HTMLElement>;

  readonly videoUrl = computed(() => this.movie()?.videoUrl ?? '');
  readonly subtitleUrl = computed(() => this.movie()?.subtitleUrl ?? '');
  readonly posterUrl = computed(() => this.movie()?.backdrop ?? this.movie()?.poster);

  constructor() {
    effect((onCleanup) => {
      const id = this.id();
      this.resetPlayer();
      const request = untracked(() => this.loadMovie(id));
      onCleanup(() => request.unsubscribe());
    });

    this.destroyRef.onDestroy(() => {
      this.player?.nativeElement.pause();
    });
  }

  toggleSubtitles(): void {
    const next = !this.subtitlesEnabled();
    this.subtitlesEnabled.set(next);
    this.applySubtitleMode(next);
  }

  setPlaybackRate(rate: number): void {
    this.playbackRate.set(rate);
    const video = this.player?.nativeElement;
    if (video) video.playbackRate = rate;
  }

  async toggleFullscreen(): Promise<void> {
    const shell = this.playerShell?.nativeElement;
    const video = this.player?.nativeElement;
    if (!shell) return;
    try {
      if (document.fullscreenElement) {
        await document.exitFullscreen();
        return;
      }
      if (shell.requestFullscreen) {
        await shell.requestFullscreen();
      } else if (video) {
        const iosVideo = video as unknown as { webkitEnterFullscreen?: () => void };
        iosVideo.webkitEnterFullscreen?.();
      }
    } catch {
      // Fullscreen can be blocked by the browser; the native video control remains available.
    }
  }

  onLoadedMetadata(): void {
    const video = this.player?.nativeElement;
    if (!video) return;
    video.playbackRate = this.playbackRate();
    this.applySubtitleMode(this.subtitlesEnabled());
  }

  onPlay(): void {
    this.isPlaying.set(true);
  }

  onPause(): void {
    this.isPlaying.set(false);
  }

  onVideoError(): void {
    this.videoError.set(true);
  }

  onFullscreenChange(): void {
    this.isFullscreen.set(!!document.fullscreenElement);
  }

  retry(): void {
    this.resetPlayer();
    this.loadMovie(this.id());
  }

  private applySubtitleMode(enabled: boolean): void {
    const video = this.player?.nativeElement;
    if (!video) return;
    for (const track of Array.from(video.textTracks)) {
      if (track.kind === 'subtitles' || track.kind === 'captions') {
        track.mode = enabled ? 'showing' : 'hidden';
      }
    }
  }

  private resetPlayer(): void {
    this.player?.nativeElement?.pause();
    this.movie.set(undefined);
    this.loading.set(true);
    this.error.set(false);
    this.videoError.set(false);
    this.subtitlesEnabled.set(true);
    this.playbackRate.set(1);
    this.isPlaying.set(false);
  }

  private loadMovie(id: string): Subscription {
    return this.movies
      .getMovie(id)
      .pipe(
        catchError((error: unknown) => {
          if (error instanceof HttpErrorResponse && error.status === 404) {
            this.error.set(false);
          } else {
            this.error.set(true);
          }
          return of(null);
        }),
        finalize(() => this.loading.set(false)),
      )
      .subscribe((movie) => {
        if (!movie) return;
        this.movie.set(movie);
        this.title.setTitle(`Regarder ${movie.title} · Neo4flix`);
      });
  }
}
