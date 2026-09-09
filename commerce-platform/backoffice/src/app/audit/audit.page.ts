import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditAdminApi, AuditEntryView, AuditSearchFilters } from './audit.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

/**
 * Every recorded staff write — the read side of `StaffAudit`, which has been
 * accumulating rows since Phase 1 with no way to see them until now.
 */
@Component({
  selector: 'app-audit-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, DataGridComponent],
  templateUrl: './audit.page.html',
  styleUrl: './audit.page.scss',
})
export class AuditAdminPageComponent {

  private readonly api = inject(AuditAdminApi);

  protected readonly page = signal(0);
  protected readonly size = 50;
  protected readonly result = signal<AdminPage<AuditEntryView> | null>(null);
  protected readonly loading = signal(true);
  protected readonly entityTypes = signal<readonly string[]>([]);
  protected readonly actions = signal<readonly string[]>([]);

  protected entityType = '';
  protected entityId = '';
  protected action = '';
  protected staffEmail = '';
  protected from = '';
  protected to = '';

  protected readonly columns: readonly DataGridColumn<AuditEntryView>[] = [
    { key: 'createdAt', label: 'When', render: e => new Date(e.createdAt).toLocaleString('en-IN') },
    { key: 'staffEmail', label: 'Who' },
    { key: 'action', label: 'Action', cellClass: () => 'pill' },
    { key: 'entityType', label: 'Entity', render: e => e.entityType + (e.entityId ? ` · ${e.entityId}` : '') },
    { key: 'detail', label: 'Detail', render: e => this.detailSummary(e.detail) },
  ];
  protected readonly rowKey = (entry: AuditEntryView): string => entry.id;

  constructor() {
    void this.api.entityTypes().then(types => this.entityTypes.set(types));
    void this.api.actions().then(actions => this.actions.set(actions));
    void this.load();
  }

  protected async search(): Promise<void> {
    this.page.set(0);
    await this.load();
  }

  protected async clear(): Promise<void> {
    this.entityType = '';
    this.entityId = '';
    this.action = '';
    this.staffEmail = '';
    this.from = '';
    this.to = '';
    await this.search();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    const filters: AuditSearchFilters = {
      entityType: this.entityType || undefined,
      entityId: this.entityId.trim() || undefined,
      action: this.action || undefined,
      staffEmail: this.staffEmail.trim() || undefined,
      from: this.from ? new Date(this.from).toISOString() : undefined,
      to: this.to ? new Date(this.to).toISOString() : undefined,
    };
    this.result.set(await this.api.search(filters, this.page(), this.size));
    this.loading.set(false);
  }

  private detailSummary(detail: Record<string, unknown>): string {
    const entries = Object.entries(detail);
    if (entries.length === 0) return '—';
    return entries.map(([k, v]) => `${k}: ${JSON.stringify(v)}`).join(', ');
  }
}
