import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ReturnsAdminApi, ReturnView, InspectionResult } from './returns.api';
import { StaffAuthStore } from '../auth/staff-auth.store';

@Component({
  selector: 'app-return-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  templateUrl: './return-detail.page.html',
  styleUrl: './return-detail.page.scss',
})
export class ReturnDetailPageComponent {

  private readonly api = inject(ReturnsAdminApi);
  private readonly auth = inject(StaffAuthStore);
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
    await this.run(() => this.api.approve(this.code));
  }

  protected async reject(): Promise<void> {
    if (!this.rejectReason.trim()) return;
    await this.run(() => this.api.reject(this.code, this.rejectReason.trim()));
  }

  protected async schedulePickup(): Promise<void> {
    if (!this.pickupCarrier.trim() || !this.pickupTrackingId.trim()) return;
    await this.run(() => this.api.schedulePickup(this.code,
      this.pickupCarrier.trim(), this.pickupTrackingId.trim()));
  }

  protected async markInTransit(): Promise<void> {
    await this.run(() => this.api.markInTransit(this.code));
  }

  protected async markReceived(): Promise<void> {
    await this.run(() => this.api.markReceived(this.code));
  }

  protected async submitInspection(): Promise<void> {
    const lines = this.view()?.lines ?? [];
    const results: InspectionResult[] = lines.map(line => {
      const decision = this.qcFor(line.id);
      return { returnEntryId: line.id, passed: decision.passed, note: decision.note || undefined };
    });
    await this.run(() => this.api.inspect(this.code, results));
  }

  protected async refund(): Promise<void> {
    await this.run(() => this.api.refund(this.code));
  }

  private async load(): Promise<void> {
    this.view.set(await this.api.one(this.code));
  }

  private async run(action: () => Promise<ReturnView>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      this.view.set(await action());
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'That action failed.');
    } finally {
      this.busy.set(false);
    }
  }

  protected money(amount: number | null): string {
    if (amount === null) return '—';
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR',
      maximumFractionDigits: 2 }).format(amount);
  }
}
