import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CatalogAdminApi, AdminCategoryView } from '../catalog/catalog.api';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/**
 * The order departments appear in on the storefront's main menu.
 *
 * <h2>Why a screen of its own</h2>
 *
 * Ordering is the one thing about a department that is not a property of the
 * department — it only exists relative to the others. A position field on the
 * category form would mean typing numbers and hoping no two collide, which is
 * exactly the failure the API was built to prevent: it takes a whole ordering,
 * not one position.
 *
 * <h2>Only active departments</h2>
 *
 * The server orders every active root category and rejects a list that is not a
 * permutation of them, so this screen shows exactly that set. An archived
 * category is not in the menu, and a child is ordered within its parent rather
 * than here.
 *
 * <p>Nothing is saved until Save is pressed. Reordering is a sequence of small
 * moves, and saving each one would write half-finished orderings to a live menu.
 */
@Component({
  selector: 'app-department-order-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, LoadingIndicatorComponent],
  templateUrl: './department-order.page.html',
  styleUrl: './department-order.page.scss',
})
export class DepartmentOrderPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly notifications = inject(NotificationService);

  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  /** The working order — what the menu would look like if saved now. */
  protected readonly departments = signal<readonly AdminCategoryView[]>([]);

  /** What the server last told us, to compare against and to revert to. */
  private readonly saved = signal<readonly string[]>([]);

  protected readonly dirty = computed(() => {
    const current = this.departments().map(d => d.code);
    const original = this.saved();
    return current.length !== original.length
      || current.some((code, index) => code !== original[index]);
  });

  constructor() {
    void this.load();
  }

  protected move(index: number, direction: -1 | 1): void {
    const target = index + direction;
    const current = [...this.departments()];
    if (target < 0 || target >= current.length) return;
    [current[index], current[target]] = [current[target], current[index]];
    this.departments.set(current);
  }

  protected revert(): void {
    const byCode = new Map(this.departments().map(d => [d.code, d]));
    this.departments.set(this.saved().map(code => byCode.get(code)!));
  }

  protected async save(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      const codes = this.departments().map(d => d.code);
      await this.api.orderDepartments(codes);
      this.saved.set(codes);
      this.notifications.success('Menu order saved.');
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      const message = problem?.error?.detail ?? 'The new order could not be saved.';
      this.error.set(message);
      this.notifications.error(message);
    } finally {
      this.busy.set(false);
    }
  }

  private async load(): Promise<void> {
    this.loading.set(true);
    try {
      const all = await this.api.listCategories();
      // The same set the server will order, matched to its own ORDER BY:
      // active roots, by position, with code breaking a tie. Anything else here
      // and the first save would be rejected as an incomplete ordering.
      const departments = all
        .filter(c => c.status === 'ACTIVE' && c.parentCodes.length === 0)
        .sort((a, b) => a.position - b.position || a.code.localeCompare(b.code));
      this.departments.set(departments);
      this.saved.set(departments.map(d => d.code));
    } catch {
      this.error.set('The categories could not be loaded.');
    } finally {
      this.loading.set(false);
    }
  }
}
