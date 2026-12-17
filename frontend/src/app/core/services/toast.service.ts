import { Injectable, computed, signal } from '@angular/core';

export type ToastKind = 'success' | 'error' | 'info';

export interface ToastState {
  id: number;
  title: string;
  message: string;
  kind: ToastKind;
  duration: number;
}

const TOAST_META: Record<ToastKind, { title: string; duration: number }> = {
  success: { title: 'C’est fait', duration: 4200 },
  error: { title: 'Un problème est survenu', duration: 6000 },
  info: { title: 'Bon à savoir', duration: 5000 },
};

@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly state = signal<ToastState | null>(null);
  private timer?: ReturnType<typeof setTimeout>;
  private nextId = 0;

  readonly current = this.state.asReadonly();
  readonly message = computed(() => this.state()?.message ?? '');

  show(message: string, kind: ToastKind = 'success', title?: string): void {
    const text = message.trim();
    if (!text) return;

    clearTimeout(this.timer);
    const meta = TOAST_META[kind];
    this.state.set({
      id: ++this.nextId,
      title: title?.trim() || meta.title,
      message: text,
      kind,
      duration: meta.duration,
    });
    this.timer = setTimeout(() => this.dismiss(), meta.duration);
  }

  success(message: string, title?: string): void {
    this.show(message, 'success', title);
  }

  error(message: string, title?: string): void {
    this.show(message, 'error', title);
  }

  info(message: string, title?: string): void {
    this.show(message, 'info', title);
  }

  dismiss(): void {
    clearTimeout(this.timer);
    this.timer = undefined;
    this.state.set(null);
  }
}
