import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { PromotionsAdminApi, PromotionDetails, Mechanic } from './promotions.api';
import { StoresAdminApi, StoreView } from '../stores/stores.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

/**
 * The mechanic picker deliberately offers only the four shapes {@code
 * PromotionRules} evaluates — a free-form condition/action builder would let
 * an admin author a promotion that looks saved but silently never fires.
 */
@Component({
  selector: 'app-promotion-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './promotion-edit.page.html',
  styleUrl: './promotion-edit.page.scss',
})
export class PromotionEditPageComponent {

  private readonly api = inject(PromotionsAdminApi);
  private readonly storesApi = inject(StoresAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal('UNPUBLISHED');
  protected readonly stores = signal<readonly StoreView[]>([]);

  protected newCode = '';
  protected name = '';
  protected description = '';
  protected firedMessage = '';
  protected potentialMessage = '';
  protected priority = 500;
  protected startAt = '';
  protected endAt = '';
  protected excludeFromDisplay = false;
  protected selectedStoreIds = new Set<string>();

  protected hasMinOrderValue = false;
  protected minOrderValue: number | null = null;
  protected hasPercentOff = false;
  protected percentOff: number | null = null;
  protected hasPercentOffCap = false;
  protected percentOffCap: number | null = null;
  protected hasAmountOff = false;
  protected amountOff: number | null = null;
  protected freeDelivery = false;

  constructor() {
    void this.storesApi.list({ size: 100, sort: 'name', direction: 'asc' })
      .then(page => this.stores.set(page.data));
    if (this.code) void this.load(this.code);
  }

  protected toggleStore(storeId: string, checked: boolean): void {
    if (checked) this.selectedStoreIds.add(storeId);
    else this.selectedStoreIds.delete(storeId);
  }

  protected get hasAnyAction(): boolean {
    return this.hasPercentOff || this.hasAmountOff || this.freeDelivery;
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim() || !this.hasAnyAction) return;
    this.busy.set(true);
    this.error.set(null);
    const mechanic: Mechanic = {
      minOrderValue: this.hasMinOrderValue ? this.minOrderValue : null,
      percentOff: this.hasPercentOff ? this.percentOff : null,
      percentOffCap: this.hasPercentOff && this.hasPercentOffCap ? this.percentOffCap : null,
      amountOff: this.hasAmountOff ? this.amountOff : null,
      freeDelivery: this.freeDelivery,
    };
    const details: PromotionDetails = {
      name: this.name.trim(),
      description: this.description.trim() || null,
      firedMessage: this.firedMessage.trim() || null,
      potentialMessage: this.potentialMessage.trim() || null,
      priority: this.priority,
      startAt: this.startAt ? new Date(this.startAt).toISOString() : null,
      endAt: this.endAt ? new Date(this.endAt).toISOString() : null,
      excludeFromDisplay: this.excludeFromDisplay,
      storeIds: [...this.selectedStoreIds],
      mechanic,
    };
    try {
      if (this.isNew) {
        const created = await this.api.create(this.newCode.trim(), details);
        this.notifications.success('Promotion created.');
        void this.router.navigate(['/promotions', created.code]);
      } else {
        await this.api.update(this.code!, details);
        this.notifications.success('Promotion saved.');
        this.status.set(await this.api.one(this.code!).then(p => p.status));
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async publish(): Promise<void> {
    await this.transition(() => this.api.publish(this.code!), 'Promotion published.');
  }

  protected async deactivate(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Deactivate this promotion?',
      message: 'It stops firing for any cart until republished.',
      confirmLabel: 'Deactivate',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.deactivate(this.code!), 'Promotion deactivated.');
  }

  protected async archive(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Archive this promotion?',
      message: 'This is permanent — an archived promotion cannot be edited or republished.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.archive(this.code!), 'Promotion archived.');
  }

  private async load(code: string): Promise<void> {
    const p = await this.api.one(code);
    this.name = p.name;
    this.description = p.description ?? '';
    this.firedMessage = p.firedMessage ?? '';
    this.potentialMessage = p.potentialMessage ?? '';
    this.priority = p.priority;
    this.startAt = p.startAt ? p.startAt.slice(0, 16) : '';
    this.endAt = p.endAt ? p.endAt.slice(0, 16) : '';
    this.excludeFromDisplay = p.excludeFromDisplay;
    this.selectedStoreIds = new Set(p.storeIds);
    this.status.set(p.status);

    const m = p.mechanic;
    this.hasMinOrderValue = m.minOrderValue !== null;
    this.minOrderValue = m.minOrderValue;
    this.hasPercentOff = m.percentOff !== null;
    this.percentOff = m.percentOff;
    this.hasPercentOffCap = m.percentOffCap !== null;
    this.percentOffCap = m.percentOffCap;
    this.hasAmountOff = m.amountOff !== null;
    this.amountOff = m.amountOff;
    this.freeDelivery = m.freeDelivery;

    this.loading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.status.set(await this.api.one(this.code!).then(p => p.status));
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
