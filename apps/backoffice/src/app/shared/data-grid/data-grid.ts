import { Component, ChangeDetectionStrategy, input, output, signal, effect } from '@angular/core';
import { PagerComponent } from '../pager/pager';
import { DataGridColumn, DataGridSort, BulkAction } from './data-grid.model';

/**
 * The one table every list screen in the back office renders through —
 * paging, sorting, selection and bulk actions built once instead of per
 * screen. It owns none of the state it displays: `page`/`sort` are inputs
 * a page's own store sets, exactly like `PagerComponent` today, so this
 * wraps that component rather than duplicating its paging math.
 *
 * <p>Selection is page-local by design — it clears whenever `rows`
 * changes identity (a fresh page, a reload after a bulk action). Selecting
 * across pages would need stable cross-page identity no current screen
 * has a use for; add it if a real screen needs it, not ahead of one.
 */
@Component({
  selector: 'app-data-grid',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PagerComponent],
  templateUrl: './data-grid.html',
  styleUrl: './data-grid.scss',
})
export class DataGridComponent<T> {
  readonly columns = input.required<readonly DataGridColumn<T>[]>();
  readonly rows = input.required<readonly T[]>();
  readonly rowKey = input.required<(row: T) => string>();
  readonly totalCount = input.required<number>();
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly sort = input<DataGridSort | null>(null);
  readonly loading = input(false);
  readonly selectable = input(false);
  readonly bulkActions = input<readonly BulkAction<T>[]>([]);
  readonly emptyMessage = input('No results.');
  /** Opt-in per screen — a grid nobody wired a `rowClick` handler to shouldn't look clickable. */
  readonly clickableRows = input(false);

  readonly pageChange = output<number>();
  readonly sortChange = output<DataGridSort>();
  readonly selectionChange = output<readonly T[]>();
  readonly rowClick = output<T>();

  private readonly selectedKeys = signal<ReadonlySet<string>>(new Set());

  constructor() {
    // A fresh set of rows (new page, post-action reload) invalidates any prior selection.
    effect(() => {
      this.rows();
      this.selectedKeys.set(new Set());
      this.selectionChange.emit([]);
    });
  }

  protected colCount(): number {
    return this.columns().length + (this.selectable() ? 1 : 0);
  }

  protected cellValue(row: T, col: DataGridColumn<T>): string {
    if (col.render) return col.render(row);
    const value = (row as Record<string, unknown>)[col.key];
    return value == null ? '' : String(value);
  }

  protected toggleSort(col: DataGridColumn<T>): void {
    if (!col.sortable) return;
    const current = this.sort();
    const dir = current?.key === col.key && current.dir === 'asc' ? 'desc' : 'asc';
    this.sortChange.emit({ key: col.key, dir });
  }

  protected isSelected(row: T): boolean {
    return this.selectedKeys().has(this.rowKey()(row));
  }

  protected toggleRow(row: T): void {
    const key = this.rowKey()(row);
    const next = new Set(this.selectedKeys());
    if (next.has(key)) next.delete(key); else next.add(key);
    this.selectedKeys.set(next);
    this.emitSelection(next);
  }

  protected toggleAll(): void {
    const next = this.allSelected() ? new Set<string>() : new Set(this.rows().map(r => this.rowKey()(r)));
    this.selectedKeys.set(next);
    this.emitSelection(next);
  }

  protected allSelected(): boolean {
    const rows = this.rows();
    return rows.length > 0 && rows.every(r => this.selectedKeys().has(this.rowKey()(r)));
  }

  protected selectedRows(): T[] {
    const keys = this.selectedKeys();
    return this.rows().filter(r => keys.has(this.rowKey()(r)));
  }

  protected async runBulkAction(action: BulkAction<T>): Promise<void> {
    await action.run(this.selectedRows());
  }

  private emitSelection(keys: ReadonlySet<string>): void {
    this.selectionChange.emit(this.rows().filter(r => keys.has(this.rowKey()(r))));
  }
}
