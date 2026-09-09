import { Component, ChangeDetectionStrategy, inject, signal, viewChild, afterNextRender } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SiteHeaderComponent } from '../../shared/site-header/site-header';
import { SiteFooterComponent } from '../../shared/site-footer/site-footer';
import { StoreContextService } from '../../core/store-context';
import { UserStore } from './user.store';
import { AddressBookComponent } from './address-book';
import { OrderHistoryComponent } from '../orders/order-history';

export type AccountSection = 'profile' | 'addresses' | 'orders';

interface FeatureCard {
  readonly label: string;
  readonly hint: string;
  readonly section?: AccountSection;   // switches the main panel to this section
}

const SECTION_TITLE: Record<AccountSection, string> = {
  profile: 'Update Personal Details',
  addresses: 'My Addresses',
  orders: 'My Orders',
};

/**
 * The account landing page.
 *
 * <p>Everything on it is per-customer and behind a token, so it renders on the
 * client only — there is nothing to prerender and nothing a crawler should see.
 *
 * <p>A tab per section, not a route per section: addresses and orders already
 * have their own components, and giving each a URL would mean routing,
 * guarding and SSR-excluding three pages instead of one for no reader-visible
 * benefit. Sections stay mounted and are shown or hidden with `[hidden]`
 * rather than `@if`, so switching tabs never re-fetches what a customer
 * already loaded once. A few sidebar items (Fabfamily, saved payment methods,
 * unsubscribe, account deletion) have no backing feature yet and are shown
 * disabled rather than as dead tabs, so the page matches the reference layout
 * without pretending those exist.
 */
@Component({
  selector: 'app-account-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, SiteHeaderComponent, SiteFooterComponent,
            AddressBookComponent, OrderHistoryComponent],
  templateUrl: './account.page.html',
  styleUrl: './account.page.scss',
})
export class AccountPageComponent {

  protected readonly store = inject(UserStore);
  private readonly context = inject(StoreContextService);

  private readonly addressBook = viewChild(AddressBookComponent);
  private readonly orderHistory = viewChild(OrderHistoryComponent);

  protected readonly section = signal<AccountSection>('profile');

  protected readonly editing = signal(false);
  protected editFirstName = '';
  protected editLastName = '';
  protected editEmail = '';
  protected readonly savingProfile = signal(false);

  protected readonly resetSent = signal(false);
  protected readonly resettingPassword = signal(false);

  /** What's real, in the order the reference layout shows it. */
  protected readonly cards: readonly FeatureCard[] = [
    { label: 'My Addresses', hint: 'Save addresses for a smooth checkout', section: 'addresses' },
    { label: 'Fabfamily', hint: 'Earn rewards as you shop and use them' },
    { label: 'My Orders', hint: 'Check your order status', section: 'orders' },
    { label: 'Saved Cards', hint: 'If you want to see your saved cards' },
    { label: 'Saved UPI', hint: 'Pay faster next time' },
    { label: 'Unsubscribe', hint: 'See more details if you want to unsubscribe' },
    { label: 'Delete my Account', hint: 'Permanently remove your account' },
  ];

  constructor() {
    afterNextRender(() => {
      // Each section owns its own failure. One dead call must not blank the page
      // a customer opened because something already went wrong with an order.
      void this.store.loadProfile();
      void this.addressBook()?.load();
      void this.orderHistory()?.load();
    });
  }

  protected link(path: string): string {
    return `/${this.context.market().urlPrefix}/${path}`;
  }

  protected select(section: AccountSection): void {
    this.section.set(section);
  }

  protected sectionTitle(): string {
    return SECTION_TITLE[this.section()];
  }

  protected startEdit(): void {
    const profile = this.store.profile();
    if (!profile) return;
    this.editFirstName = profile.firstName ?? '';
    this.editLastName = profile.lastName ?? '';
    this.editEmail = profile.email;
    this.editing.set(true);
  }

  protected cancelEdit(): void {
    this.editing.set(false);
  }

  protected async saveProfile(): Promise<void> {
    if (!this.editFirstName.trim() || !this.editEmail.trim()) return;
    this.savingProfile.set(true);
    const ok = await this.store.updateProfile({
      firstName: this.editFirstName.trim(),
      lastName: this.editLastName.trim(),
      email: this.editEmail.trim(),
    });
    this.savingProfile.set(false);
    if (ok) this.editing.set(false);
  }

  protected async changePassword(): Promise<void> {
    if (this.resettingPassword()) return;
    this.resettingPassword.set(true);
    const ok = await this.store.requestPasswordReset();
    this.resettingPassword.set(false);
    if (ok) this.resetSent.set(true);
  }

  protected signOut(): void {
    this.store.signOut();
    location.href = `/${this.context.market().urlPrefix}`;
  }
}
