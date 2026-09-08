import { Component, ChangeDetectionStrategy, inject, signal, HostListener } from '@angular/core';
import { Router } from '@angular/router';
import { StaffAuthStore } from '../../auth/staff-auth.store';
import { BreadcrumbComponent } from '../breadcrumb/breadcrumb';
import { EnvironmentApi } from './environment.api';

/**
 * The shell's top row: page title, global search, notifications, and the
 * signed-in operator's own menu.
 *
 * <p>Search and notifications are deliberately inert here — disabled inputs
 * with a tooltip saying so, not a fake search box that looks live and does
 * nothing. Both are real, separate phases of work (global search across
 * products/orders/customers; a notification feed) that this shell makes
 * room for without pretending to already have.
 */
@Component({
  selector: 'app-top-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BreadcrumbComponent],
  templateUrl: './top-bar.html',
  styleUrl: './top-bar.scss',
})
export class TopBarComponent {
  protected readonly auth = inject(StaffAuthStore);
  private readonly router = inject(Router);
  private readonly environmentApi = inject(EnvironmentApi);

  protected readonly menuOpen = signal(false);
  // 'local' until the real read completes — the fallback the backend itself
  // reports whenever no profile is active, so this never shows a made-up
  // placeholder the server wouldn't also say.
  protected readonly environmentName = signal('local');

  constructor() {
    void this.environmentApi.current().then(env => this.environmentName.set(env.name));
  }

  protected toggleMenu(): void {
    this.menuOpen.update(open => !open);
  }

  protected async signOut(): Promise<void> {
    await this.auth.signOut();
    void this.router.navigateByUrl('/login');
  }

  /** Closes on an outside click, the same convention the storefront's own popovers use. */
  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (!this.menuOpen()) return;
    if (!(event.target as HTMLElement).closest('.user-menu')) this.menuOpen.set(false);
  }
}
