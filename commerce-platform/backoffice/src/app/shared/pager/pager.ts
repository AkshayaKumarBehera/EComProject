import { Component, ChangeDetectionStrategy, input, output } from '@angular/core';

/** Prev/next paging, shared by every list — admin or storefront — that returns a page + a total count. */
@Component({
  selector: 'app-pager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pager">
      <button type="button" [disabled]="page() === 0" (click)="pageChange.emit(page() - 1)">
        ← Prev
      </button>
      <span>Page {{ page() + 1 }} of {{ totalPages() }} · {{ totalCount() }} total</span>
      <button type="button" [disabled]="page() + 1 >= totalPages()" (click)="pageChange.emit(page() + 1)">
        Next →
      </button>
    </div>
  `,
  styles: [`
    .pager { display: flex; align-items: center; gap: var(--s-4); margin-top: var(--s-4);
             font-size: var(--t-xs); color: var(--c-ink-muted); }
    button { font: inherit; font-size: var(--t-xs); padding: var(--s-1) var(--s-3);
             border: 1px solid var(--c-border-strong); border-radius: var(--radius);
             background: var(--c-surface); cursor: pointer; }
    button:disabled { opacity: 0.4; cursor: default; }
  `],
})
export class PagerComponent {
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly totalCount = input.required<number>();
  readonly pageChange = output<number>();

  protected totalPages(): number {
    return Math.max(1, Math.ceil(this.totalCount() / this.size()));
  }
}
