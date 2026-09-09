import { Component, ChangeDetectionStrategy, input, output } from '@angular/core';

export interface TabItem {
  readonly id: string;
  readonly label: string;
  /** Shown, but not selectable — the same "visible in the tree/shape without a
   *  dead link" pattern the Backoffice nav already uses for a planned-but-
   *  unbuilt section. */
  readonly comingSoon?: boolean;
}

/**
 * A tab strip only — it selects, the page decides what to show for the
 * selected id (usually an `@switch` in the page's own template). Matches
 * this design system's general preference for a small, data-driven
 * component over one that also owns content projection (see
 * `DataGridColumn`'s own render-function shape for the same reasoning).
 */
@Component({
  selector: 'app-tabs',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [],
  templateUrl: './tabs.html',
  styleUrl: './tabs.scss',
})
export class TabsComponent {

  readonly items = input.required<readonly TabItem[]>();
  readonly active = input.required<string>();

  readonly activeChange = output<string>();

  protected select(item: TabItem): void {
    if (item.comingSoon) return;
    this.activeChange.emit(item.id);
  }
}
