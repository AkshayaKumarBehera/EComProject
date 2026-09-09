import { Component, ChangeDetectionStrategy, inject, signal, output, afterNextRender } from '@angular/core';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { Address } from '../../user/user.models';
import { INDIAN_STATES, ShippingAddress } from '../checkout.models';

/**
 * Step one: where the parcel goes.
 *
 * <p>A signed-in customer picks from their address book; a guest types one.
 * Both produce the same {@link ShippingAddress}, because the order API takes
 * the address inline either way — a guest has nowhere to save one to.
 */
@Component({
  selector: 'app-address-step',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './address-step.html',
  styleUrl: './address-step.scss',
})
export class AddressStepComponent {

  readonly confirmed = output<ShippingAddress>();

  protected readonly auth = inject(AuthStore);
  private readonly users = inject(UserApi);

  protected readonly states = INDIAN_STATES;
  protected readonly saved = signal<readonly Address[]>([]);
  protected readonly selectedId = signal<string | null>(null);
  protected readonly adding = signal(false);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);

  constructor() {
    afterNextRender(() => { if (this.auth.isSignedIn()) void this.load(); });
  }

  private async load(): Promise<void> {
    try {
      const addresses = await this.users.addresses();
      this.saved.set(addresses);
      const preferred = addresses.find(a => a.defaultShipping) ?? addresses[0];
      if (preferred) this.selectedId.set(preferred.id);
      this.adding.set(addresses.length === 0);
    } catch {
      // An address book that will not load is not a reason to block checkout;
      // typing one still works.
      this.adding.set(true);
    }
  }

  protected select(id: string): void { this.selectedId.set(id); }

  protected startAdding(): void {
    this.formError.set(null);
    this.adding.set(true);
  }

  protected cancelAdding(): void { this.adding.set(false); }

  /** Continues with the address the customer has selected from their book. */
  protected continueWithSaved(): void {
    const address = this.saved().find(a => a.id === this.selectedId());
    if (!address) return;

    const stateCode = this.stateCodeFor(address.state);
    if (!stateCode) {
      // Better to make them confirm the state than to guess it: the code
      // decides whether this sale is CGST+SGST or IGST.
      this.formError.set('We could not recognise the state on this address. '
                       + 'Please add it again with the state selected.');
      this.adding.set(true);
      return;
    }

    this.confirmed.emit({
      recipientName: address.recipientName, phone: address.phone,
      line1: address.line1, line2: address.line2, city: address.city,
      shipStateCode: stateCode, postalCode: address.postalCode, guestEmail: null,
    });
  }

  protected async submitNew(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const field = (name: string) => {
      const input = form.elements.namedItem(name) as HTMLInputElement | HTMLSelectElement | null;
      return input ? input.value.trim() : '';
    };
    const checked = (name: string) =>
      (form.elements.namedItem(name) as HTMLInputElement | null)?.checked ?? false;

    const address: ShippingAddress = {
      recipientName: [field('firstName'), field('lastName')].filter(Boolean).join(' '),
      phone: field('phone'),
      line1: field('line1'),
      line2: field('line2') || null,
      city: field('city'),
      shipStateCode: field('shipStateCode'),
      postalCode: field('postalCode'),
      guestEmail: this.auth.isSignedIn() ? null : (field('email') || null),
    };

    // Saving to the address book is a convenience, not a precondition. If it
    // fails, the order still goes to the address they just typed.
    if (this.auth.isSignedIn()) {
      this.saving.set(true);
      try {
        const stored = await this.users.addAddress({
          label: field('label') || null,
          recipientName: address.recipientName, phone: address.phone,
          line1: address.line1, line2: address.line2, landmark: null,
          city: address.city, state: this.stateNameFor(address.shipStateCode),
          postalCode: address.postalCode,
        });
        // A separate call, so failing it does not lose the address itself.
        if (checked('makeDefault')) {
          await this.users.setDefaultShipping(stored.id).catch(() => undefined);
        }
      } catch {
        this.formError.set('We could not save this to your address book, '
                         + 'but we can still deliver here.');
      } finally {
        this.saving.set(false);
      }
    }

    this.confirmed.emit(address);
  }

  /**
   * Maps a stored state name onto its GST code.
   *
   * <p>The address book stores a display name, but tax needs the statutory
   * code. An unmatched name returns nothing rather than a guess — a wrong code
   * puts the sale in the wrong state and splits the tax the wrong way.
   */
  private stateCodeFor(name: string): string | null {
    return INDIAN_STATES.find(s => s.name.toLowerCase() === name.trim().toLowerCase())?.code
        ?? null;
  }

  private stateNameFor(code: string): string {
    return INDIAN_STATES.find(s => s.code === code)?.name ?? '';
  }
}
