import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { StoresAdminApi, StoreView, TaxConfiguration, CheckoutConfiguration } from './stores.api';
import { WebsitesAdminApi, WebsiteView, WebsiteFields, WebsiteStatus } from './websites.api';
import { StoreLocationsAdminApi, LocationView, LocationFields } from './store-locations.api';
import { StoreChannelsAdminApi, ChannelView, ChannelFields, ChannelStatus } from './store-channels.api';
import { StoreWarehousesAdminApi, WarehouseRef, StoreWarehouseAssignment } from './store-warehouses.api';
import { StorePromotionsAdminApi, PromotionSummary } from './store-promotions.api';
import { AuditAdminApi, AuditEntryView } from '../audit/audit.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { TabsComponent, TabItem } from '../shared/tabs/tabs';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn } from '../shared/data-grid/data-grid.model';

const TABS: readonly TabItem[] = [
  { id: 'general', label: 'General' },
  { id: 'websites', label: 'Websites' },
  { id: 'locations', label: 'Locations' },
  { id: 'channels', label: 'Channels' },
  { id: 'catalog', label: 'Catalog', comingSoon: true },
  { id: 'languages', label: 'Languages', comingSoon: true },
  { id: 'currencies', label: 'Currencies', comingSoon: true },
  { id: 'warehouses', label: 'Warehouses' },
  { id: 'payment', label: 'Payment Methods', comingSoon: true },
  { id: 'delivery', label: 'Delivery Methods', comingSoon: true },
  { id: 'promotions', label: 'Promotions' },
  { id: 'tax', label: 'Tax' },
  { id: 'configuration', label: 'Configuration' },
  { id: 'audit', label: 'Audit' },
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

const EMPTY_CHANNEL_FORM: ChannelFields = {
  code: '', name: '', channelType: '', domain: null, baseUrl: null, locale: null, currency: null,
  customerFacing: true,
};

/** Create when the route has no `code`; a tabbed Store Details page when it does. */
@Component({
  selector: 'app-store-edit-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent, TabsComponent,
            DataGridComponent],
  templateUrl: './store-edit.page.html',
  styleUrl: './store-edit.page.scss',
})
export class StoreEditPageComponent {

  private readonly api = inject(StoresAdminApi);
  private readonly auditApi = inject(AuditAdminApi);
  private readonly websitesApi = inject(WebsitesAdminApi);
  private readonly locationsApi = inject(StoreLocationsAdminApi);
  private readonly channelsApi = inject(StoreChannelsAdminApi);
  private readonly warehousesApi = inject(StoreWarehousesAdminApi);
  private readonly promotionsApi = inject(StorePromotionsAdminApi);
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
  protected readonly active = signal(false);
  protected readonly storeStatus = signal<StoreView['status']>('DRAFT');
  protected storeId = '';
  protected rowVersion = 0;

  protected newCode = '';
  protected name = '';
  protected defaultLocale = 'en-IN';
  protected defaultCurrency = 'INR';
  protected country = 'IN';
  protected timezone = 'Asia/Kolkata';
  protected returnWindowDays = 7;
  protected themeCode = 'kala';
  protected urlPath = '';

  /**
   * The themes the storefront bundle ships, mirroring its own `THEMES` list.
   * A free-text field here would let an operator configure a store against a
   * theme that does not exist, which the storefront can only answer by falling
   * back — so the choice is constrained at the point it is made.
   */
  protected readonly themes = [
    { code: 'kala', label: 'Kalā — heritage retail' },
    { code: 'electronics', label: 'Electronics — consumer technology' },
  ];

  protected taxForm: TaxConfiguration = { netPricing: false, externalTaxEnabled: false, taxEstimationEnabled: false };
  protected configurationForm: CheckoutConfiguration = {
    orderProcessCode: 'default-order-process', returnProcessCode: 'default-return-process',
    codEnabled: true, codSurcharge: 0, codMaxOrderValue: null, customerAllowedToIgnoreSuggestions: false,
    captchaCheckEnabled: false, expressCheckoutEnabled: false, checkoutFlowGroup: null,
    pickupInStoreMode: 'DISABLED', requestedRetrievalDateEnabled: false,
  };

  protected readonly websites = signal<readonly WebsiteView[]>([]);
  protected readonly websitesLoading = signal(false);
  protected readonly websiteFormOpen = signal(false);
  protected websiteForm: WebsiteFields = { ...EMPTY_WEBSITE_FORM };

  protected readonly locations = signal<readonly LocationView[]>([]);
  protected readonly locationsLoading = signal(false);
  protected readonly locationFormOpen = signal(false);
  protected locationForm: LocationFields = { ...EMPTY_LOCATION_FORM };

  protected readonly channels = signal<readonly ChannelView[]>([]);
  protected readonly channelsLoading = signal(false);
  protected readonly channelFormOpen = signal(false);
  protected channelForm: ChannelFields = { ...EMPTY_CHANNEL_FORM };

  protected readonly availableWarehouses = signal<readonly WarehouseRef[]>([]);
  protected readonly warehouseAssignments = signal<readonly StoreWarehouseAssignment[]>([]);
  protected readonly warehousesLoading = signal(false);
  protected warehouseToAssign = '';

  protected readonly availablePromotions = signal<readonly PromotionSummary[]>([]);
  protected readonly assignedPromotions = signal<readonly PromotionSummary[]>([]);
  protected readonly promotionsLoading = signal(false);
  protected promotionToAssign = '';

  protected readonly auditEntries = signal<readonly AuditEntryView[]>([]);
  protected readonly auditLoading = signal(false);
  protected readonly auditColumns: readonly DataGridColumn<AuditEntryView>[] = [
    { key: 'createdAt', label: 'When', render: e => new Date(e.createdAt).toLocaleString('en-IN') },
    { key: 'staffEmail', label: 'Who' },
    { key: 'action', label: 'Action' },
  ];
  protected readonly auditRowKey = (entry: AuditEntryView): string => entry.id;

  constructor() {
    if (this.code) void this.load(this.code);
  }

  protected selectTab(id: string): void {
    this.activeTab.set(id);
    if (id === 'websites' && this.websites().length === 0) void this.loadWebsites();
    if (id === 'locations' && this.locations().length === 0) void this.loadLocations();
    if (id === 'channels' && this.channels().length === 0) void this.loadChannels();
    if (id === 'warehouses' && this.warehouseAssignments().length === 0) void this.loadWarehouses();
    if (id === 'promotions' && this.assignedPromotions().length === 0) void this.loadPromotions();
    if (id === 'audit' && this.auditEntries().length === 0) void this.loadAudit();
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
          this.timezone.trim(), this.returnWindowDays, this.themeCode,
          this.urlPath.trim().toLowerCase(), this.rowVersion);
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

  protected async archiveStore(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Archive this store?',
      message: 'Archived stores remain available for audit but cannot be reopened.',
      confirmLabel: 'Archive',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.transition(() => this.api.changeStatus(this.code!, 'ARCHIVED'), 'Store archived.');
  }

  protected async deleteStore(): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Delete this draft store?',
      message: 'This permanently removes the draft. Configured stores should be archived instead.',
      confirmLabel: 'Delete draft',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.api.delete(this.code!);
      this.notifications.success('Draft store deleted.');
      await this.router.navigate(['/stores']);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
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

  // ---------------------------------------------------------------- channels

  protected toggleChannelForm(): void {
    this.channelFormOpen.update(open => !open);
    if (this.channelFormOpen()) this.channelForm = { ...EMPTY_CHANNEL_FORM };
  }

  protected async createChannel(): Promise<void> {
    if (this.busy() || !this.channelForm.code.trim() || !this.channelForm.channelType.trim()) return;
    this.busy.set(true);
    try {
      await this.channelsApi.create(this.storeId, this.channelForm);
      this.notifications.success('Channel created.');
      this.channelFormOpen.set(false);
      await this.loadChannels();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async toggleChannelStatus(channel: ChannelView): Promise<void> {
    const next: ChannelStatus = channel.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    this.busy.set(true);
    try {
      await this.channelsApi.changeStatus(this.storeId, channel.id, next);
      this.notifications.success(next === 'ACTIVE' ? 'Channel activated.' : 'Channel deactivated.');
      await this.loadChannels();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setPrimaryChannel(channel: ChannelView): Promise<void> {
    this.busy.set(true);
    try {
      await this.channelsApi.setPrimary(this.storeId, channel.id);
      this.notifications.success('Primary channel set.');
      await this.loadChannels();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async deleteChannel(channel: ChannelView): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Remove this channel?',
      message: `${channel.name} will no longer be listed as a sales surface for this store.`,
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.channelsApi.delete(this.storeId, channel.id);
      this.notifications.success('Channel removed.');
      await this.loadChannels();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadChannels(): Promise<void> {
    this.channelsLoading.set(true);
    this.channels.set(await this.channelsApi.list(this.storeId));
    this.channelsLoading.set(false);
  }

  // -------------------------------------------------------------- warehouses

  protected async assignWarehouse(): Promise<void> {
    if (this.busy() || !this.warehouseToAssign) return;
    this.busy.set(true);
    try {
      await this.warehousesApi.assign(this.storeId, this.warehouseToAssign);
      this.notifications.success('Warehouse assigned.');
      this.warehouseToAssign = '';
      await this.loadWarehouses();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setWarehousePriority(assignment: StoreWarehouseAssignment, priority: number): Promise<void> {
    this.busy.set(true);
    try {
      await this.warehousesApi.setPriority(this.storeId, assignment.warehouseId, priority);
      await this.loadWarehouses();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async unassignWarehouse(assignment: StoreWarehouseAssignment): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Unassign this warehouse?',
      message: `${assignment.warehouseName} will no longer be sourced from for this store's orders.`,
      confirmLabel: 'Unassign',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.warehousesApi.unassign(this.storeId, assignment.warehouseId);
      this.notifications.success('Warehouse unassigned.');
      await this.loadWarehouses();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected unassignedWarehouses(): readonly WarehouseRef[] {
    const assignedIds = new Set(this.warehouseAssignments().map(a => a.warehouseId));
    return this.availableWarehouses().filter(w => !assignedIds.has(w.id));
  }

  private async loadWarehouses(): Promise<void> {
    this.warehousesLoading.set(true);
    const [available, assignments] = await Promise.all([
      this.warehousesApi.available(this.storeId),
      this.warehousesApi.list(this.storeId),
    ]);
    this.availableWarehouses.set(available);
    this.warehouseAssignments.set(assignments);
    this.warehousesLoading.set(false);
  }

  // -------------------------------------------------------------- promotions

  protected async assignPromotion(): Promise<void> {
    if (this.busy() || !this.promotionToAssign) return;
    this.busy.set(true);
    try {
      await this.promotionsApi.assign(this.storeId, this.promotionToAssign);
      this.notifications.success('Promotion assigned. If it was live, republish it to pick up the change.');
      this.promotionToAssign = '';
      await this.loadPromotions();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async unassignPromotion(promotion: PromotionSummary): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Unassign this promotion?',
      message: `${promotion.name} will no longer run on this store. If it is live, republish it to pick up the change.`,
      confirmLabel: 'Unassign',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.promotionsApi.unassign(this.storeId, promotion.code);
      this.notifications.success('Promotion unassigned.');
      await this.loadPromotions();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected unassignedPromotions(): readonly PromotionSummary[] {
    const assignedCodes = new Set(this.assignedPromotions().map(p => p.code));
    return this.availablePromotions().filter(p => !assignedCodes.has(p.code));
  }

  private async loadPromotions(): Promise<void> {
    this.promotionsLoading.set(true);
    const [available, assigned] = await Promise.all([
      this.promotionsApi.available(this.storeId),
      this.promotionsApi.assigned(this.storeId),
    ]);
    this.availablePromotions.set(available);
    this.assignedPromotions.set(assigned);
    this.promotionsLoading.set(false);
  }

  // ------------------------------------------------------------------- audit

  /**
   * Two of this store's own audit events (STORE_WAREHOUSE_ASSIGNED/UNASSIGNED)
   * record the store's UUID as entityId; every other STORE-type event records
   * its code — a pre-existing inconsistency across when each was written.
   * Querying both and merging client-side is simpler and lower-risk than
   * rewriting either convention this deep into the feature.
   */
  private async loadAudit(): Promise<void> {
    this.auditLoading.set(true);
    try {
      const [byCode, byId] = await Promise.all([
        this.auditApi.search({ entityType: 'STORE', entityId: this.code ?? undefined }, 0, 50),
        this.auditApi.search({ entityType: 'STORE', entityId: this.storeId }, 0, 50),
      ]);
      const merged = new Map<string, AuditEntryView>();
      for (const entry of [...byCode.items, ...byId.items]) merged.set(entry.id, entry);
      this.auditEntries.set([...merged.values()].sort((a, b) => b.createdAt.localeCompare(a.createdAt)));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.auditLoading.set(false);
    }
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
    this.themeCode = store.themeCode;
    this.urlPath = store.urlPath ?? '';
    this.active.set(store.active);
    this.storeStatus.set(store.status);
    this.rowVersion = store.rowVersion;
    this.taxForm = { ...store.taxConfiguration };
    this.configurationForm = { ...store.configuration };
    this.loading.set(false);
  }

  // ------------------------------------------------------------ tax/configuration

  protected async saveTax(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      const updated = await this.api.updateTax(this.code!, this.taxForm, this.rowVersion);
      this.taxForm = { ...updated.taxConfiguration };
      this.rowVersion = updated.rowVersion;
      this.notifications.success('Tax configuration saved.');
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveConfiguration(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      const updated = await this.api.updateConfiguration(this.code!, this.configurationForm, this.rowVersion);
      this.configurationForm = { ...updated.configuration };
      this.rowVersion = updated.rowVersion;
      this.notifications.success('Configuration saved.');
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async transition(action: () => Promise<unknown>, successMessage: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      const store = await this.api.one(this.code!);
      this.active.set(store.active);
      this.storeStatus.set(store.status);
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
