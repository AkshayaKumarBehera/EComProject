import { Injectable, signal } from '@angular/core';

export type NotificationTone = 'success' | 'error' | 'info';

export interface Notification {
  readonly id: number;
  readonly message: string;
  readonly tone: NotificationTone;
}

const AUTO_DISMISS_MS = 5000;

/** Toasts for the whole app — one queue, rendered by the toast stack mounted at the root. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly items = signal<readonly Notification[]>([]);
  private nextId = 0;

  readonly notifications = this.items.asReadonly();

  success(message: string): void {
    this.push(message, 'success');
  }

  error(message: string): void {
    this.push(message, 'error');
  }

  info(message: string): void {
    this.push(message, 'info');
  }

  dismiss(id: number): void {
    this.items.update(list => list.filter(n => n.id !== id));
  }

  private push(message: string, tone: NotificationTone): void {
    const id = this.nextId++;
    this.items.update(list => [...list, { id, message, tone }]);
    setTimeout(() => this.dismiss(id), AUTO_DISMISS_MS);
  }
}
