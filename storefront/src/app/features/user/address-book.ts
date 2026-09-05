import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { UserApi } from './user.api';
import { Address, AddressInput } from './user.models';

/**
 * The address book.
 *
 * <p>One list with default-shipping and default-billing pointers, rather than two
 * separate lists. People reuse the same address for both, and keeping two copies
 * means two records drifting apart — and a customer correcting only one of them.
 */
@Component({
  selector: 'app-address-book',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './address-book.html',
  styleUrl: './address-book.scss',
})
export class AddressBookComponent {

  private readonly api = inject(UserApi);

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
    this.formOpen.set(true);
    this.error.set(null);
  }

  protected closeForm(): void {
    this.formOpen.set(false);
    this.editing.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const value = (name: string) =>
      (form.elements.namedItem(name) as HTMLInputElement).value.trim();
    const makeDefault = (form.elements.namedItem('makeDefault') as HTMLInputElement).checked;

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
    };

    this.busy.set(true);
    this.error.set(null);
    try {
      const existing = this.editing();
      const saved = existing
        ? await this.api.updateAddress(existing.id, input)
        : await this.api.addAddress(input);
      if (makeDefault) await this.api.setDefaultShipping(saved.id);
      this.closeForm();
      await this.load();
    } catch (failure: unknown) {
      // The server validates the PIN code shape too; surface its reason rather
      // than a generic failure, since the customer can act on it.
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
