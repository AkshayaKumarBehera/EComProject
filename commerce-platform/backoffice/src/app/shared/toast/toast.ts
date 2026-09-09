import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { NotificationService } from '../../core/notification.service';

/** Mounted once at the app root; renders the queue `NotificationService` holds. */
@Component({
  selector: 'app-toast-stack',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './toast.html',
  styleUrl: './toast.scss',
})
export class ToastStackComponent {
  protected readonly notifications = inject(NotificationService);

  protected dismiss(id: number): void {
    this.notifications.dismiss(id);
  }
}
