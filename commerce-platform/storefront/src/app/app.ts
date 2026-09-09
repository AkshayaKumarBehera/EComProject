import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet],
  template: `
    <a class="skip" href="#main">Skip to content</a>
    <router-outlet />
  `,
  styles: [`
    .skip { position: absolute; left: -9999px; top: 0; background: var(--c-ink);
            color: #fff; padding: var(--s-3) var(--s-4); z-index: 100; }
    .skip:focus { left: 0; }
  `],
})
export class App {}
