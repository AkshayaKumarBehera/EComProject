import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CouponsAdminApi, CouponDetails } from './coupons.api';
import { PromotionsAdminApi, PromotionSummary } from '../promotions/promotions.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

@Component({
  selector: 'app-coupon-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './coupon-edit.page.html',
  styleUrl: './coupon-edit.page.scss',
})
export class CouponEditPageComponent {

  private readonly api = inject(CouponsAdminApi);
  private readonly promotionsApi = inject(PromotionsAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly active = signal(true);
  protected readonly redemptionCount = signal(0);
  protected readonly promotions = signal<readonly PromotionSummary[]>([]);

  protected newCode = '';
  protected name = '';
  protected startAt = '';
  protected endAt = '';
  protected maxTotalRedemptions: number | null = null;
  protected maxRedemptionsPerCustomer: number | null = 1;
  protected selectedPromotionCodes = new Set<string>();

  constructor() {
    void this.promotionsApi.list().then(promotions => this.promotions.set(promotions));
    if (this.code) void this.load(this.code);
  }

  protected togglePromotion(promotionCode: string, checked: boolean): void {
    if (checked) this.selectedPromotionCodes.add(promotionCode);
    else this.selectedPromotionCodes.delete(promotionCode);
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    const details: CouponDetails = {
      name: this.name.trim(),
      active: this.active(),
      startAt: this.startAt ? new Date(this.startAt).toISOString() : null,
      endAt: this.endAt ? new Date(this.endAt).toISOString() : null,
      maxTotalRedemptions: this.maxTotalRedemptions,
      maxRedemptionsPerCustomer: this.maxRedemptionsPerCustomer,
      promotionCodes: [...this.selectedPromotionCodes],
    };
    try {
      if (this.isNew) {
        const created = await this.api.create(this.newCode.trim(), details);
        this.notifications.success('Coupon created.');
        void this.router.navigate(['/coupons', created.code]);
      } else {
        await this.api.update(this.code!, details);
        this.notifications.success('Coupon saved.');
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deactivate(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Deactivate this coupon?',
      message: 'Customers can no longer redeem it.',
      confirmLabel: 'Deactivate',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.deactivate(this.code!), 'Coupon deactivated.');
  }

  protected async activateCoupon(): Promise<void> {
    await this.transition(() => this.api.activate(this.code!), 'Coupon activated.');
  }

  private async load(code: string): Promise<void> {
    const c = await this.api.one(code);
    this.name = c.name;
    this.startAt = c.startAt ? c.startAt.slice(0, 16) : '';
    this.endAt = c.endAt ? c.endAt.slice(0, 16) : '';
    this.maxTotalRedemptions = c.maxTotalRedemptions;
    this.maxRedemptionsPerCustomer = c.maxRedemptionsPerCustomer;
    this.selectedPromotionCodes = new Set(c.promotionCodes);
    this.active.set(c.active);
    this.redemptionCount.set(c.redemptionCount);
    this.loading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.active.set(await this.api.one(this.code!).then(c => c.active));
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
