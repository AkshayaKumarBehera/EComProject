import { Component, ChangeDetectionStrategy, inject, signal, computed } from '@angular/core';
import { CommerceContextService } from '../../core/commerce-context';
import { Region, RegionsService } from '../../core/regions';
import { addressFormatFor, countryName } from '../../core/address-formats';
import { UserApi } from './user.api';
import { Address, AddressInput } from './user.models';

/**
 * The address book.
 *
 * <p>One list with default-shipping and default-billing pointers, rather than two
 * separate lists. People reuse the same address for both, and keeping two copies
 * means two records drifting apart — and a customer correcting only one of them.
 *
 * <p>Addresses can be in any country the shop sells to. India keeps its form
 * (PIN code, state by name, +91 mobile); elsewhere the form takes that
 * country's postcode and, where it has them, a state or province from its
 * list — the same list regional tax rates are keyed on.
 */
@Component({
  selector: 'app-address-book',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './address-book.html',
  styleUrl: './address-book.scss',
})
export class AddressBookComponent {

  private readonly api = inject(UserApi);
  private readonly commerce = inject(CommerceContextService);
  private readonly regionLists = inject(RegionsService);

  /** Every country a market of this site delivers to; India alone on a pre-market site. */
  protected readonly countries = computed(() => {
    const codes = new Set<string>();
    for (const market of this.commerce.markets()) {
      for (const c of market.countries?.length ? market.countries : [market.country]) {
        if (c) codes.add(c.toUpperCase());
      }
    }
    if (!codes.size) codes.add('IN');
    return [...codes].map(code => ({ code, name: countryName(code) }))
      .sort((a, b) => a.name.localeCompare(b.name));
  });

  /** The country the open form is for. */
  protected readonly formCountry = signal('IN');
  protected readonly domestic = computed(() => this.formCountry() === 'IN');
  protected readonly format = computed(() => addressFormatFor(this.formCountry()));
  protected readonly regions = signal<readonly Region[]>([]);
  protected readonly countryName = countryName;

  protected readonly addresses = signal<readonly Address[]>([]);
  protected readonly formOpen = signal(false);
  protected readonly editing = signal<Address | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  async load(): Promise<void> {
    try {
      this.addresses.set(await this.api.addresses());
    } catch {
      this.error.set('We could not load your addresses.');
    }
  }

  protected openForm(address?: Address): void {
    this.editing.set(address ?? null);
    void this.chooseCountry(address?.country || this.commerce.country() || 'IN');
    this.formOpen.set(true);
    this.error.set(null);
  }

  protected async chooseCountry(country: string): Promise<void> {
    const code = (country || 'IN').toUpperCase();
    this.formCountry.set(code);
    this.regions.set([]);
    if (code === 'IN') return;
    const list = await this.regionLists.regionsOf(code);
    if (this.formCountry() === code) this.regions.set(list);
  }

  /** The region code for a saved state name, so editing preselects it. */
  protected regionCodeFor(state: string | undefined): string {
    if (!state) return '';
    const s = state.trim().toLowerCase();
    return this.regions().find(r => r.name.toLowerCase() === s || r.code.toLowerCase() === s)?.code
        ?? '';
  }

  protected closeForm(): void {
    this.formOpen.set(false);
    this.editing.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const value = (name: string) =>
      (form.elements.namedItem(name) as HTMLInputElement | HTMLSelectElement | null)?.value.trim() ?? '';
    const makeDefault = (form.elements.namedItem('makeDefault') as HTMLInputElement).checked;
    const makeDefaultBilling = (form.elements.namedItem('makeDefaultBilling') as HTMLInputElement).checked;

    const input: AddressInput = {
      label: value('label') || null,
      recipientName: value('recipientName'),
      phone: value('phone'),
      line1: value('line1'),
      line2: value('line2') || null,
      landmark: value('landmark') || null,
      city: value('city'),
      state: value('state'),
      postalCode: value('postalCode'),
      country: this.formCountry(),
    };

    this.busy.set(true);
    this.error.set(null);
    try {
      const existing = this.editing();
      const saved = existing
        ? await this.api.updateAddress(existing.id, input)
        : await this.api.addAddress(input);
      if (makeDefault) await this.api.setDefaultShipping(saved.id);
      // Express checkout uses both defaults, so the book has to let a customer set each.
      if (makeDefaultBilling) await this.api.setDefaultBilling(saved.id);
      this.closeForm();
      await this.load();
    } catch (failure: unknown) {
      // The server validates the postcode and state for the country too; surface
      // its reason rather than a generic failure, since the customer can act on it.
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'We could not save that address.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async remove(address: Address): Promise<void> {
    await this.api.deleteAddress(address.id);
    await this.load();
  }
}
