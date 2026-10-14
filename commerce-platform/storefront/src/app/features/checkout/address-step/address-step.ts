import { Component, ChangeDetectionStrategy, inject, signal, input, output, afterNextRender, computed, effect } from '@angular/core';
import { CommerceContextService } from '../../../core/commerce-context';
import { Region, RegionsService } from '../../../core/regions';
import { AuthStore } from '../../user/auth.store';
import { UserApi } from '../../user/user.api';
import { Address } from '../../user/user.models';
import { ExpressOffer, ExpressReason, INDIAN_STATES, ShippingAddress } from '../checkout.models';
import { addressFormatFor, countryName } from '../../../core/address-formats';

/**
 * Step one: where the parcel goes.
 *
 * <p>A signed-in customer picks from their address book; a guest types one.
 * Both produce the same {@link ShippingAddress}, because the order API takes
 * the address inline either way — a guest has nowhere to save one to.
 *
 * <p>The address is always in the country the shop is set to. The cart was
 * priced, taxed and given delivery options for that country, so the form does
 * not offer another; changing country is done in the header, which re-prices
 * the cart. Outside India the form asks for that country's postcode and region
 * instead of a PIN and a GST state.
 */
@Component({
  selector: 'app-address-step',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './address-step.html',
  styleUrl: './address-step.scss',
})
export class AddressStepComponent {

  readonly confirmed = output<ShippingAddress>();

  /**
   * What express checkout would do for this shopper, from the server. The card
   * below appears only when it is available; otherwise, for the two reasons the
   * shopper can fix, a line says how.
   */
  readonly expressOffer = input<ExpressOffer | null>(null);
  /** The shopper chose to use their default shipping and billing addresses. */
  readonly expressChosen = output<void>();

  /** An explanation for the reasons a shopper can act on; null for the rest. */
  protected readonly expressHint = computed<string | null>(() => {
    const offer = this.expressOffer();
    if (!offer || offer.available) return null;
    const hints: Partial<Record<ExpressReason, string>> = {
      NO_DEFAULT_SHIPPING: 'Set a default shipping and billing address in your account to use express checkout.',
      NO_DEFAULT_BILLING: 'Set a default billing address in your account to use express checkout.',
      COUNTRY_MISMATCH: 'Your default shipping address is in a different country from this bag, '
                      + 'so express checkout is not available.',
    };
    return offer.reason ? hints[offer.reason] ?? null : null;
  });

  protected readonly auth = inject(AuthStore);
  private readonly users = inject(UserApi);
  private readonly commerce = inject(CommerceContextService);

  /** Where this cart delivers. A site with no market resolved is the Indian one. */
  protected readonly country = computed(() => this.commerce.country() ?? 'IN');
  protected readonly domestic = computed(() => this.country() === 'IN');
  protected readonly countryName = computed(() => countryName(this.country()));
  protected readonly format = computed(() => addressFormatFor(this.country()));

  private readonly regionLists = inject(RegionsService);
  /**
   * The country's states or provinces. A list rather than free text, because
   * a regional tax rate applies only to the region it names, and "N.Y." names
   * nothing. Empty for a country without regions, where the field is optional
   * text (a UK county, say).
   */
  protected readonly regions = signal<readonly Region[]>([]);

  protected readonly states = INDIAN_STATES;
  private readonly book = signal<readonly Address[]>([]);
  /** Only addresses in this cart's country: any other would be refused at placement. */
  protected readonly saved = computed(() =>
    this.book().filter(a => (a.country || 'IN').toUpperCase() === this.country()));
  protected readonly selectedId = signal<string | null>(null);
  protected readonly adding = signal(false);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);

  constructor() {
    afterNextRender(() => { if (this.auth.isSignedIn()) void this.load(); });
    effect(() => {
      const country = this.country();
      if (country === 'IN') { this.regions.set([]); return; }
      void this.regionLists.regionsOf(country).then(list => {
        if (this.country() === country) this.regions.set(list);
      });
    });
  }

  private async load(): Promise<void> {
    try {
      this.book.set(await this.users.addresses());
      const addresses = this.saved();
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
    if (this.domestic() && !stateCode) {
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
      shipStateCode: this.domestic() ? stateCode : null, postalCode: address.postalCode,
      guestEmail: null, shipCountry: this.country(),
      shipRegion: this.domestic() ? null : address.state || null,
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
      shipStateCode: this.domestic() ? field('shipStateCode') : null,
      postalCode: field('postalCode'),
      guestEmail: this.auth.isSignedIn() ? null : (field('email') || null),
      shipCountry: this.country(),
      shipRegion: this.domestic() ? null : (field('shipRegion') || null),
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
          city: address.city,
          // India stores the state's name; elsewhere the region code, which
          // the server stores by name too.
          state: this.domestic() ? this.stateNameFor(address.shipStateCode ?? '')
                                 : address.shipRegion ?? '',
          postalCode: address.postalCode, country: this.country(),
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
