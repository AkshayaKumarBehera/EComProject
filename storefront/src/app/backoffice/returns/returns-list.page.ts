import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ReturnsAdminApi, AdminReturnSummary } from './returns.api';
import { AdminPage } from '../admin-page.model';
import { PagerComponent } from '../../shared/pager/pager';

@Component({
  selector: 'app-returns-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, PagerComponent],
  templateUrl: './returns-list.page.html',
  styleUrl: './returns-list.page.scss',
})
export class ReturnsAdminListPageComponent {

  private readonly api = inject(ReturnsAdminApi);

  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly result = signal<AdminPage<AdminReturnSummary> | null>(null);
  protected readonly loading = signal(true);

  constructor() {
    void this.load();
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.load();
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    this.result.set(await this.api.list(this.page(), this.size));
    this.loading.set(false);
  }

  protected createdOn(iso: string): string {
    return new Date(iso).toLocaleString('en-IN',
      { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
  }
}
