import { Component, ChangeDetectionStrategy, input } from '@angular/core';

/** A page or panel waiting on its first load — not for a list's own in-table loading row, see `DataGridComponent`. */
@Component({
  selector: 'app-loading-indicator',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<p class="loading">{{ message() }}</p>`,
  styles: [`
    .loading { color: var(--c-ink-muted); font-size: var(--t-sm); padding: var(--s-6) 0; }
  `],
})
export class LoadingIndicatorComponent {
  readonly message = input('Loading…');
}
