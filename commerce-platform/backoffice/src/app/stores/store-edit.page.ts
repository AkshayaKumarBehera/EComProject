import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { StoresAdminApi, StoreView } from './stores.api';
import { WebsitesAdminApi, WebsiteView, WebsiteFields, WebsiteStatus } from './websites.api';
import { StoreLocationsAdminApi, LocationView, LocationFields } from './store-locations.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { TabsComponent, TabItem } from '../shared/tabs/tabs';

const TABS: readonly TabItem[] = [
  { id: 'general', label: 'General' },
  { id: 'websites', label: 'Websites' },
  { id: 'locations', label: 'Locations' },
  { id: 'channels', label: 'Channels', comingSoon: true },
  { id: 'catalog', label: 'Catalog', comingSoon: true },
  { id: 'languages', label: 'Languages', comingSoon: true },
  { id: 'currencies', label: 'Currencies', comingSoon: true },
  { id: 'warehouses', label: 'Warehouses', comingSoon: true },
  { id: 'payment', label: 'Payment Methods', comingSoon: true },
  { id: 'delivery', label: 'Delivery Methods', comingSoon: true },
  { id: 'promotions', label: 'Promotions', comingSoon: true },
  { id: 'configuration', label: 'Configuration', comingSoon: true },
  { id: 'audit', label: 'Audit', comingSoon: true },
];

const EMPTY_WEBSITE_FORM: WebsiteFields = {
  code: '', name: '', websiteType: null, domain: '', baseUrl: '', secureUrl: null,
  defaultLocale: 'en-IN', defaultCurrency: 'INR', country: 'IN', region: null, timezone: null,
  contactEmail: null, contactPhone: null, logoMediaId: null, faviconMediaId: null,
  seoTitle: null, seoDescription: null,
  checkoutEnabled: true, guestCheckoutEnabled: true, customerRegistrationEnabled: true,
};

const EMPTY_LOCATION_FORM: LocationFields = {
  code: '', name: '', addressLine1: '', addressLine2: null, city: '', region: null, postalCode: null,
  country: 'IN', contactName: null, contactEmail: null, contactPhone: null,
  latitude: null, longitude: null, timezone: null, locationType: 'STORE',
};

/** Create when the route has no `code`; a tabbed Store Details page when it does. */
@Component({
  selector: 'app-store-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent, TabsComponent],
  templateUrl: './store-edit.page.html',
  styleUrl: './store-edit.page.scss',
})
export class StoreEditPageComponent {

  private readonly api = inject(StoresAdminApi);
  private readonly websitesApi = inject(WebsitesAdminApi);
  private readonly locationsApi = inject(StoreLocationsAdminApi);
  private readonly router = inject(Router);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly code = inject(ActivatedRoute).snapshot.paramMap.get('code');
  protected readonly isNew = this.code === null;

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('general');

  protected readonly loading = signal(!this.isNew);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly active = signal(true);
  protected storeId = '';
  protected rowVersion = 0;

  protected newCode = '';
  protected name = '';
  protected defaultLocale = 'en-IN';
  protected defaultCurrency = 'INR';
  protected country = 'IN';
  protected timezone = 'Asia/Kolkata';
  protected returnWindowDays = 7;

  protected readonly websites = signal<readonly WebsiteView[]>([]);
  protected readonly websitesLoading = signal(false);
  protected readonly websiteFormOpen = signal(false);
  protected websiteForm: WebsiteFields = { ...EMPTY_WEBSITE_FORM };

  protected readonly locations = signal<readonly LocationView[]>([]);
  protected readonly locationsLoading = signal(false);
  protected readonly locationFormOpen = signal(false);
  protected locationForm: LocationFields = { ...EMPTY_LOCATION_FORM };

  constructor() {
    if (this.code) void this.load(this.code);
  }

  protected selectTab(id: string): void {
    this.activeTab.set(id);
    if (id === 'websites' && this.websites().length === 0) void this.loadWebsites();
    if (id === 'locations' && this.locations().length === 0) void this.loadLocations();
  }

  protected async save(): Promise<void> {
    if (this.busy() || !this.name.trim()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      if (this.isNew) {
        const created = await this.api.create(this.newCode.trim(), this.name.trim(),
          this.defaultLocale.trim(), this.defaultCurrency.trim(), this.country.trim(),
          this.timezone.trim(), this.returnWindowDays);
        this.notifications.success('Store created.');
        void this.router.navigate(['/stores', created.code]);
      } else {
        await this.api.update(this.code!, this.name.trim(), this.country.trim(),
          this.timezone.trim(), this.returnWindowDays, this.rowVersion);
        this.notifications.success('Store saved.');
        await this.load(this.code!);
      }
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deactivate(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Take this store offline?',
      message: 'Shoppers on this channel will no longer be able to browse or check out.',
      confirmLabel: 'Deactivate',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.deactivate(this.code!), 'Store deactivated.');
  }

  protected async activateStore(): Promise<void> {
    await this.transition(() => this.api.activate(this.code!), 'Store activated.');
  }

  // ---------------------------------------------------------------- websites

  protected toggleWebsiteForm(): void {
    this.websiteFormOpen.update(open => !open);
    if (this.websiteFormOpen()) this.websiteForm = { ...EMPTY_WEBSITE_FORM };
  }

  protected async createWebsite(): Promise<void> {
    if (this.busy() || !this.websiteForm.code.trim() || !this.websiteForm.domain.trim()) return;
    this.busy.set(true);
    try {
      await this.websitesApi.create(this.storeId, this.websiteForm);
      this.notifications.success('Website created.');
      this.websiteFormOpen.set(false);
      await this.loadWebsites();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async toggleWebsiteStatus(website: WebsiteView): Promise<void> {
    const next: WebsiteStatus = website.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    this.busy.set(true);
    try {
      await this.websitesApi.changeStatus(website.id, next);
      this.notifications.success(next === 'ACTIVE' ? 'Website activated.' : 'Website deactivated.');
      await this.loadWebsites();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadWebsites(): Promise<void> {
    this.websitesLoading.set(true);
    const page = await this.websitesApi.listByStore(this.storeId);
    this.websites.set(page.items);
    this.websitesLoading.set(false);
  }

  // --------------------------------------------------------------- locations

  protected toggleLocationForm(): void {
    this.locationFormOpen.update(open => !open);
    if (this.locationFormOpen()) this.locationForm = { ...EMPTY_LOCATION_FORM };
  }

  protected async createLocation(): Promise<void> {
    if (this.busy() || !this.locationForm.code.trim() || !this.locationForm.addressLine1.trim()) return;
    this.busy.set(true);
    try {
      await this.locationsApi.create(this.storeId, this.locationForm);
      this.notifications.success('Location added.');
      this.locationFormOpen.set(false);
      await this.loadLocations();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setPrimaryLocation(location: LocationView): Promise<void> {
    this.busy.set(true);
    try {
      await this.locationsApi.setPrimary(this.storeId, location.id);
      this.notifications.success('Primary location set.');
      await this.loadLocations();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deleteLocation(location: LocationView): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Remove this location?',
      message: `${location.name} will no longer appear in the store locator.`,
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.locationsApi.delete(this.storeId, location.id);
      this.notifications.success('Location removed.');
      await this.loadLocations();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadLocations(): Promise<void> {
    this.locationsLoading.set(true);
    this.locations.set(await this.locationsApi.list(this.storeId));
    this.locationsLoading.set(false);
  }

  // -------------------------------------------------------------------- misc

  private async load(code: string): Promise<void> {
    const store: StoreView = await this.api.one(code);
    this.storeId = store.id;
    this.name = store.name;
    this.defaultLocale = store.defaultLocale;
    this.defaultCurrency = store.defaultCurrency;
    this.country = store.country;
    this.timezone = store.timezone;
    this.returnWindowDays = store.returnWindowDays;
    this.active.set(store.active);
    this.rowVersion = store.rowVersion;
    this.loading.set(false);
  }

  private async transition(action: () => Promise<void>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      const store = await this.api.one(this.code!);
      this.active.set(store.active);
      this.rowVersion = store.rowVersion;
      this.notifications.success(successMessage);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
