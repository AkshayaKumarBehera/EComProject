import { Component, ChangeDetectionStrategy, inject, HostListener } from '@angular/core';
import { ConfirmationService } from '../../core/confirmation.service';

/** Mounted once at the app root; renders nothing until a page calls `ConfirmationService.confirm(...)`. */
@Component({
  selector: 'app-confirmation-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './confirmation-dialog.html',
  styleUrl: './confirmation-dialog.scss',
})
export class ConfirmationDialogComponent {
  protected readonly confirmation = inject(ConfirmationService);

  protected confirm(): void {
    this.confirmation.resolve(true);
  }

  protected cancel(): void {
    this.confirmation.resolve(false);
  }

  @HostListener('document:keydown.escape')
  protected onEscape(): void {
    if (this.confirmation.current()) this.cancel();
  }
}
