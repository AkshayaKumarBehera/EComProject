import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { StoresAdminApi } from './stores.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

/** Create when the route has no `code`, edit when it does — mirrors `ProductEditPageComponent`. */
@Component({
  selector: 'app-store-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './store-edit.page.html',
  styleUrl: './store-edit.page.scss',
})
export class StoreEditPageComponent {

  private readonly api = inject(StoresAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly active = signal(true);

  protected newCode = '';
  protected name = '';
  protected defaultLocale = 'en-IN';
  protected defaultCurrency = 'INR';
  protected country = 'IN';
  protected timezone = 'Asia/Kolkata';
  protected returnWindowDays = 7;

  constructor() {
    if (this.code) void this.load(this.code);
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      if (this.isNew) {
        const created = await this.api.create(this.newCode.trim(), this.name.trim(),
          this.defaultLocale.trim(), this.defaultCurrency.trim(), this.country.trim(),
          this.timezone.trim(), this.returnWindowDays);
        this.notifications.success('Store created.');
        void this.router.navigate(['/stores', created.code]);
      } else {
        await this.api.update(this.code!, this.name.trim(), this.country.trim(),
          this.timezone.trim(), this.returnWindowDays);
        this.notifications.success('Store saved.');
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deactivate(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Take this store offline?',
      message: 'Shoppers on this channel will no longer be able to browse or check out.',
      confirmLabel: 'Deactivate',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.deactivate(this.code!), 'Store deactivated.');
  }

  protected async activateStore(): Promise<void> {
    await this.transition(() => this.api.activate(this.code!), 'Store activated.');
  }

  private async load(code: string): Promise<void> {
    const store = await this.api.one(code);
    this.name = store.name;
    this.defaultLocale = store.defaultLocale;
    this.defaultCurrency = store.defaultCurrency;
    this.country = store.country;
    this.timezone = store.timezone;
    this.returnWindowDays = store.returnWindowDays;
    this.active.set(store.active);
    this.loading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.active.set(await this.api.one(this.code!).then(s => s.active));
      this.notifications.success(successMessage);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
