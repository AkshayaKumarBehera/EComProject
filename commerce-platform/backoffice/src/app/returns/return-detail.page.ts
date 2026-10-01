import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { formatMoney } from '../shared/money';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ReturnsAdminApi, ReturnView, InspectionResult } from './returns.api';
import { StaffAuthStore } from '../auth/staff-auth.store';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

@Component({
  selector: 'app-return-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './return-detail.page.html',
  styleUrl: './return-detail.page.scss',
})
export class ReturnDetailPageComponent {

  private readonly api = inject(ReturnsAdminApi);
  private readonly auth = inject(StaffAuthStore);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);
  private readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code')!;

  protected readonly view = signal<ReturnView | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected rejectReason = '';
  protected pickupCarrier = '';
  protected pickupTrackingId = '';
  // One checked-and-noted decision per line, keyed by return-entry id.
  protected qc = new Map<string, { passed: boolean; note: string }>();

  constructor() {
    void this.load();
  }

  protected canOperate(): boolean {
    return this.auth.has('ADMIN', 'CUSTOMER_SERVICE', 'INVENTORY');
  }

  protected canInspectOrRefund(): boolean {
    return this.auth.has('ADMIN', 'INVENTORY');
  }

  protected qcFor(lineId: string): { passed: boolean; note: string } {
    let entry = this.qc.get(lineId);
    if (!entry) {
      entry = { passed: true, note: '' };
      this.qc.set(lineId, entry);
    }
    return entry;
  }

  protected async approve(): Promise<void> {
    await this.run(() => this.api.approve(this.code), 'Return approved.');
  }

  protected async reject(): Promise<void> {
    if (!this.rejectReason.trim()) return;
    await this.run(() => this.api.reject(this.code, this.rejectReason.trim()), 'Return rejected.');
  }

  protected async schedulePickup(): Promise<void> {
    if (!this.pickupCarrier.trim() || !this.pickupTrackingId.trim()) return;
    await this.run(() => this.api.schedulePickup(this.code,
      this.pickupCarrier.trim(), this.pickupTrackingId.trim()), 'Pickup scheduled.');
  }

  protected async markInTransit(): Promise<void> {
    await this.run(() => this.api.markInTransit(this.code), 'Marked in transit.');
  }

  protected async markReceived(): Promise<void> {
    await this.run(() => this.api.markReceived(this.code), 'Marked received.');
  }

  protected async submitInspection(): Promise<void> {
    const lines = this.view()?.lines ?? [];
    const results: InspectionResult[] = lines.map(line => {
      const decision = this.qcFor(line.id);
      return { returnEntryId: line.id, passed: decision.passed, note: decision.note || undefined };
    });
    await this.run(() => this.api.inspect(this.code, results), 'Inspection submitted.');
  }

  protected async refund(): Promise<void> {
    const amount = this.money(this.view()?.refundTotal ?? null);
    const confirmed = await this.confirmation.confirm({
      title: 'Issue refund?',
      message: `This issues a refund of ${amount} and cannot be undone.`,
      confirmLabel: 'Issue refund',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.run(() => this.api.refund(this.code), 'Refund issued.');
  }

  private async load(): Promise<void> {
    this.view.set(await this.api.one(this.code));
  }

  private async run(action: () => Promise<ReturnView>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      this.view.set(await action());
      this.notifications.success(successMessage);
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'That action failed.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }

  /** A refund is denominated in whatever the customer paid on the order. */
  protected money(amount: number | null): string {
    if (amount === null) return '—';
    return formatMoney(amount, this.view()?.currency);
  }
}
