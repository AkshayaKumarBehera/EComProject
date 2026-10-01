import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { LowerCasePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ContentAdminApi, SegmentView } from './content.api';
import { StoresAdminApi, StoreView } from '../stores/stores.api';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { NotificationService } from '../core/notification.service';

/**
 * Audiences a page version can be targeted at.
 *
 * <p>Only LOCATION is evaluated when a page is served. A CUSTOMER or DEVICE
 * segment can be created and attached, and a version targeted at one will simply
 * not be shown — the screen says so, because an author who does not know that
 * would reasonably read a missing campaign as a bug.
 */
@Component({
  selector: 'app-segments-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LowerCasePipe, LoadingIndicatorComponent],
  templateUrl: './segments.page.html',
  styleUrl: './content.scss',
})
export class SegmentsPageComponent {

  private readonly api = inject(ContentAdminApi);
  private readonly storesApi = inject(StoresAdminApi);
  private readonly notifications = inject(NotificationService);

  protected readonly stores = signal<readonly StoreView[]>([]);
  protected readonly segments = signal<readonly SegmentView[]>([]);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);

  protected storeId = '';
  protected code = '';
  protected name = '';
  protected type: 'LOCATION' | 'CUSTOMER' | 'DEVICE' = 'LOCATION';
  protected countries = '';

  constructor() {
    void this.loadStores();
  }

  private async loadStores(): Promise<void> {
    try {
      const page = await this.storesApi.list({ size: 100 });
      this.stores.set(page.data ?? []);
      const first = this.stores()[0];
      if (first) {
        this.storeId = first.id;
        await this.load();
      }
    } finally {
      this.loading.set(false);
    }
  }

  protected async load(): Promise<void> {
    if (!this.storeId) return;
    this.loading.set(true);
    try {
      this.segments.set(await this.api.segments(this.storeId));
    } finally {
      this.loading.set(false);
    }
  }

  /** True for the types a page is never actually served for. */
  protected notEvaluated(segment: SegmentView): boolean {
    return segment.type !== 'LOCATION';
  }

  protected describe(segment: SegmentView): string {
    const countries = (segment.rule as { countries?: string[] })?.countries;
    return countries?.length ? countries.join(', ') : JSON.stringify(segment.rule ?? {});
  }

  protected async create(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      const rule = this.type === 'LOCATION'
        ? { countries: this.countries.split(',').map(c => c.trim().toUpperCase()).filter(Boolean) }
        : {};
      await this.api.createSegment(this.storeId, this.code.trim(), this.name.trim(),
        this.type, rule);
      this.code = '';
      this.name = '';
      this.countries = '';
      await this.load();
      this.notifications.success('Segment created');
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.notifications.error(problem?.error?.detail ?? 'That did not work.');
    } finally {
      this.busy.set(false);
    }
  }
}
