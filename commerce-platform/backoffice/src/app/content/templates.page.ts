import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { ContentAdminApi, TemplateView } from './content.api';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';

/**
 * Page templates and the slots they offer.
 *
 * <p>Read-only: templates are part of the storefront's rendering, so adding one
 * means adding a layout to build it with. What this screen exists for is the
 * question an author cannot otherwise answer — which slots a template has, and
 * what each will accept — because a component saved to a slot that does not
 * exist is refused, and one saved to the wrong slot renders nowhere.
 */
@Component({
  selector: 'app-templates-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [LoadingIndicatorComponent],
  templateUrl: './templates.page.html',
  styleUrl: './content.scss',
})
export class TemplatesPageComponent {

  private readonly api = inject(ContentAdminApi);

  protected readonly templates = signal<readonly TemplateView[]>([]);
  protected readonly loading = signal(true);

  constructor() {
    void this.load();
  }

  private async load(): Promise<void> {
    try {
      this.templates.set(await this.api.templates());
    } finally {
      this.loading.set(false);
    }
  }
}
