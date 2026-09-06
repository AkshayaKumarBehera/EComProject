import { Injectable, signal } from '@angular/core';

export interface ConfirmationRequest {
  readonly title: string;
  readonly message: string;
  readonly confirmLabel?: string;
  readonly cancelLabel?: string;
  readonly tone?: 'default' | 'danger';
}

/**
 * One confirmation dialog for the whole app, mounted once at the root and
 * driven by whatever the current request is — so a page asks a question
 * ("issue this refund?") without owning any dialog markup itself.
 *
 * <p>Only one confirmation can be open at a time; a second `confirm()`
 * before the first resolves replaces it and leaves the first caller's
 * promise pending forever. No screen today asks two questions at once, so
 * this hasn't mattered — it would if one ever does.
 */
@Injectable({ providedIn: 'root' })
export class ConfirmationService {
  private readonly request = signal<ConfirmationRequest | null>(null);
  private resolver: ((confirmed: boolean) => void) | null = null;

  readonly current = this.request.asReadonly();

  confirm(request: ConfirmationRequest): Promise<boolean> {
    this.request.set(request);
    return new Promise<boolean>(resolve => {
      this.resolver = resolve;
    });
  }

  resolve(confirmed: boolean): void {
    const resolver = this.resolver;
    this.resolver = null;
    this.request.set(null);
    resolver?.(confirmed);
  }
}
