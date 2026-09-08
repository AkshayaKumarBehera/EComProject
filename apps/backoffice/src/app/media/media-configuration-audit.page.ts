import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MediaAdminApi, AuditEntryView } from './media.api';
import { AdminPage } from '../admin-page.model';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

/** Every recorded change to media storage/URL configuration — the read side of MEDIA_CONFIGURATION_UPDATED audit rows. */
@Component({
  selector: 'app-media-configuration-audit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DataGridComponent],
  templateUrl: './media-configuration-audit.page.html',
  styleUrl: './media-configuration-audit.page.scss',
})
export class MediaConfigurationAuditPageComponent {

  private readonly api = inject(MediaAdminApi);

  protected readonly page = signal(0);
  protected readonly size = 50;
  protected readonly result = signal<AdminPage<AuditEntryView> | null>(null);
  protected readonly loading = signal(true);

  protected readonly columns: readonly DataGridColumn<AuditEntryView>[] = [
    { key: 'createdAt', label: 'When', render: e => new Date(e.createdAt).toLocaleString('en-IN') },
    { key: 'staffEmail', label: 'Who' },
    { key: 'detail', label: 'What changed', render: e => this.summarize(e.detail) },
  ];
  protected readonly rowKey = (entry: AuditEntryView): string => entry.id;

  constructor() {
    void this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.configurationAudit(this.page(), this.size));
    this.loading.set(false);
  }

  private summarize(detail: Record<string, unknown>): string {
    const reason = detail['reason'];
    const versions = detail['previousVersion'] != null ? `v${detail['previousVersion']} → v${detail['newVersion']}` : '';
    return [versions, reason ? `"${reason}"` : ''].filter(Boolean).join(' — ') || '—';
  }
}
