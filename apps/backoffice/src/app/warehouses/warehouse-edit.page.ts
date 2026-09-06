import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { WarehousesAdminApi, WarehouseDetails, WAREHOUSE_TYPES } from './warehouses.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';

/** Create when the route has no `code`, edit when it does — mirrors `StoreEditPageComponent`. */
@Component({
  selector: 'app-warehouse-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent],
  templateUrl: './warehouse-edit.page.html',
  styleUrl: './warehouse-edit.page.scss',
})
export class WarehouseEditPageComponent {

  private readonly api = inject(WarehousesAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;
  protected readonly warehouseTypes = WAREHOUSE_TYPES;

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly active = signal(true);

  protected newCode = '';
  protected warehouseType: string = WAREHOUSE_TYPES[0];
  protected name = '';
  protected displayName = '';
  protected line1 = '';
  protected line2 = '';
  protected city = '';
  protected state = '';
  protected stateCode = '';
  protected postalCode = '';
  protected country = 'IN';
  protected phone = '';
  protected pickupEnabled = false;
  protected shipsOrders = true;
  protected sourcingEnabled = true;
  protected sourcingPriority = 0;

  constructor() {
    if (this.code) void this.load(this.code);
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    const details: WarehouseDetails = {
      name: this.name.trim(),
      displayName: this.displayName.trim() || null,
      line1: this.line1.trim() || null,
      line2: this.line2.trim() || null,
      city: this.city.trim() || null,
      state: this.state.trim() || null,
      stateCode: this.stateCode.trim() || null,
      postalCode: this.postalCode.trim() || null,
      country: this.country.trim(),
      phone: this.phone.trim() || null,
      pickupEnabled: this.pickupEnabled,
      shipsOrders: this.shipsOrders,
      sourcingEnabled: this.sourcingEnabled,
      sourcingPriority: this.sourcingPriority,
    };
    try {
      if (this.isNew) {
        const created = await this.api.create(this.newCode.trim(), this.warehouseType, details);
        this.notifications.success('Warehouse created.');
        void this.router.navigate(['/warehouses', created.code]);
      } else {
        await this.api.update(this.code!, details);
        this.notifications.success('Warehouse saved.');
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deactivate(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Take this warehouse offline?',
      message: 'It stops receiving new sourcing and pickup traffic.',
      confirmLabel: 'Deactivate',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.deactivate(this.code!), 'Warehouse deactivated.');
  }

  protected async activateWarehouse(): Promise<void> {
    await this.transition(() => this.api.activate(this.code!), 'Warehouse activated.');
  }

  private async load(code: string): Promise<void> {
    const w = await this.api.one(code);
    this.warehouseType = w.warehouseType;
    this.name = w.name;
    this.displayName = w.displayName ?? '';
    this.line1 = w.line1 ?? '';
    this.line2 = w.line2 ?? '';
    this.city = w.city ?? '';
    this.state = w.state ?? '';
    this.stateCode = w.stateCode ?? '';
    this.postalCode = w.postalCode ?? '';
    this.country = w.country;
    this.phone = w.phone ?? '';
    this.pickupEnabled = w.pickupEnabled;
    this.shipsOrders = w.shipsOrders;
    this.sourcingEnabled = w.sourcingEnabled;
    this.sourcingPriority = w.sourcingPriority;
    this.active.set(w.active);
    this.loading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      this.active.set(await this.api.one(this.code!).then(w => w.active));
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
