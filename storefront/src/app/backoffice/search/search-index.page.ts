import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

@Component({
  selector: 'app-search-index-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './search-index.page.html',
  styleUrl: './search-index.page.scss',
})
export class SearchIndexAdminPageComponent {

  private readonly http = inject(HttpClient);

  protected readonly busy = signal(false);
  protected readonly queued = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);

  protected async reindex(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.queued.set(null);
    try {
      const result = await firstValueFrom(
        this.http.post<{ queued: number }>('/admin/v1/search/reindex', {}));
      this.queued.set(result.queued);
    } catch {
      this.error.set('Could not queue a reindex.');
    } finally {
      this.busy.set(false);
    }
  }
}
