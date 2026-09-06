import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ConfirmationDialogComponent } from './shared/confirmation-dialog/confirmation-dialog';
import { ToastStackComponent } from './shared/toast/toast';

@Component({
  selector: 'app-root',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, ConfirmationDialogComponent, ToastStackComponent],
  template: `
    <router-outlet />
    <app-confirmation-dialog />
    <app-toast-stack />
  `,
})
export class App {}
