import { Component, ChangeDetectionStrategy, input } from '@angular/core';

/** An inline, actionable error banner — the failed action stays on screen so the operator can retry it. */
@Component({
  selector: 'app-error-state',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<p class="error" role="alert">{{ message() }}</p>`,
  styles: [`
    .error { color: var(--c-danger); font-size: var(--t-sm); font-weight: var(--w-semibold);
             padding: var(--s-3) var(--s-4); border-radius: var(--radius);
             background: color-mix(in srgb, var(--c-danger) 10%, transparent); margin: 0 0 var(--s-4); }
  `],
})
export class ErrorStateComponent {
  readonly message = input.required<string>();
}
