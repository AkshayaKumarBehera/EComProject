import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, NavigationEnd } from '@angular/router';
import { filter, map, startWith } from 'rxjs';

/**
 * The current page's title, read off the active route's own `data.title`
 * rather than duplicated in every page component.
 *
 * <p>Every route in this app is a direct child of the shell today, so this
 * renders one level — the mechanism is what a nested route (a product's
 * detail page under a Products list, say) would extend into a real trail
 * without this component changing.
 */
@Component({
  selector: 'app-breadcrumb',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<h1>{{ title() }}</h1>`,
  styles: [`
    h1 { font-size: var(--t-xl); font-weight: var(--w-semibold); color: var(--c-ink); }
  `],
})
export class BreadcrumbComponent {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly title = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      startWith(null),
      map(() => this.currentTitle()),
    ),
    { initialValue: this.currentTitle() },
  );

  private currentTitle(): string {
    let node: ActivatedRoute | null = this.route.root;
    let title = '';
    // Optional chaining on snapshot/data, not just firstChild: right after a
    // redirect (login lands on '/', which immediately forwards to
    // '/dashboard'), this can run before every node in the chain has a
    // resolved snapshot yet — the crash this shipped with on the very first
    // real browser session, past every ng build and IT test that never
    // exercised an actual navigation.
    while (node?.firstChild) {
      node = node.firstChild;
      const routeTitle = node.snapshot?.data?.['title'] as string | undefined;
      if (routeTitle) title = routeTitle;
    }
    return title;
  }
}
