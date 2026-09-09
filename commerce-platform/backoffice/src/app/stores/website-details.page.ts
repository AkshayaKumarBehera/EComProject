import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  WebsitesAdminApi, WebsiteView, WebsiteFields, WebsiteStatus,
  WebsiteDomainView, WebsiteLanguageAssignment, WebsiteCurrencyAssignment,
  MerchantAccountRef, DeliveryModeRef, PaymentMethodView, DeliveryMethodView,
} from './websites.api';
import { AdminPublicationRow } from '../catalog/catalog.api';
import { AdminPage } from '../admin-page.model';
import { AuditAdminApi, AuditEntryView } from '../audit/audit.api';
import { ConfirmationService } from '../core/confirmation.service';
import { NotificationService } from '../core/notification.service';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { ErrorStateComponent } from '../shared/error-state/error-state';
import { TabsComponent, TabItem } from '../shared/tabs/tabs';
import { DataGridComponent } from '../shared/data-grid/data-grid';
import { DataGridColumn, BulkAction } from '../shared/data-grid/data-grid.model';

const TABS: readonly TabItem[] = [
  { id: 'general', label: 'General' },
  { id: 'domains', label: 'Domain and URLs' },
  { id: 'catalog', label: 'Catalog' },
  { id: 'languages', label: 'Languages' },
  { id: 'currencies', label: 'Currencies' },
  { id: 'payment', label: 'Payment Methods' },
  { id: 'delivery', label: 'Delivery Methods' },
  { id: 'promotions', label: 'Promotions', comingSoon: true },
  { id: 'seo', label: 'SEO', comingSoon: true },
  { id: 'configuration', label: 'Configuration', comingSoon: true },
  { id: 'audit', label: 'Audit' },
];

/**
 * A Website's own tabbed detail screen — split out from Store Details
 * (which keeps a flat, inline Websites list) once a Website needed real
 * sub-navigation of its own: Phase 1 gave it General and an inline domain
 * field; Phase 2 gives it full multi-domain management, per-website catalog
 * visibility, and language/currency assignment, none of which fit an inline
 * list on someone else's page.
 */
@Component({
  selector: 'app-website-details-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink, LoadingIndicatorComponent, ErrorStateComponent, TabsComponent, DataGridComponent],
  templateUrl: './website-details.page.html',
  styleUrl: './website-details.page.scss',
})
export class WebsiteDetailsPageComponent {

  private readonly api = inject(WebsitesAdminApi);
  private readonly auditApi = inject(AuditAdminApi);
  private readonly confirmation = inject(ConfirmationService);
  private readonly notifications = inject(NotificationService);

  protected readonly websiteId = inject(ActivatedRoute).snapshot.paramMap.get('websiteId')!;

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('general');

  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected website: WebsiteView | null = null;
  protected form: WebsiteFields = this.emptyForm();

  protected readonly domains = signal<readonly WebsiteDomainView[]>([]);
  protected readonly domainsLoading = signal(false);
  protected newDomain = '';

  protected readonly languages = signal<readonly WebsiteLanguageAssignment[]>([]);
  protected readonly languagesLoading = signal(false);
  protected newLanguage = '';

  protected readonly currencies = signal<readonly WebsiteCurrencyAssignment[]>([]);
  protected readonly currenciesLoading = signal(false);
  protected newCurrency = '';

  protected readonly availablePaymentMethods = signal<readonly MerchantAccountRef[]>([]);
  protected readonly paymentMethods = signal<readonly PaymentMethodView[]>([]);
  protected readonly paymentMethodsLoading = signal(false);
  protected merchantAccountToAdd = '';

  protected readonly availableDeliveryMethods = signal<readonly DeliveryModeRef[]>([]);
  protected readonly deliveryMethods = signal<readonly DeliveryMethodView[]>([]);
  protected readonly deliveryMethodsLoading = signal(false);
  protected deliveryModeToAdd = '';

  protected readonly catalogPage = signal(0);
  protected readonly catalogSize = 20;
  protected catalogQuery = '';
  protected readonly catalogResult = signal<AdminPage<AdminPublicationRow> | null>(null);
  protected readonly catalogLoading = signal(false);

  protected readonly catalogColumns: readonly DataGridColumn<AdminPublicationRow>[] = [
    { key: 'code', label: 'Code' },
    { key: 'name', label: 'Name' },
    { key: 'status', label: 'Status', cellClass: () => 'pill' },
    { key: 'visible', label: 'Live here', cellClass: r => r.visible ? 'pill' : '',
      render: r => r.visible ? 'YES' : 'NO' },
  ];
  protected readonly catalogRowKey = (row: AdminPublicationRow): string => row.productId;
  protected readonly catalogBulkActions: readonly BulkAction<AdminPublicationRow>[] = [
    { label: 'Publish here', run: rows => this.setCatalogPublished(rows, true),
      disabled: rows => rows.every(r => r.visible) },
    { label: 'Unpublish here', run: rows => this.setCatalogPublished(rows, false),
      disabled: rows => rows.every(r => !r.visible) },
  ];

  protected readonly auditEntries = signal<readonly AuditEntryView[]>([]);
  protected readonly auditLoading = signal(false);
  protected readonly auditColumns: readonly DataGridColumn<AuditEntryView>[] = [
    { key: 'createdAt', label: 'When', render: e => new Date(e.createdAt).toLocaleString('en-IN') },
    { key: 'staffEmail', label: 'Who' },
    { key: 'action', label: 'Action' },
  ];
  protected readonly auditRowKey = (entry: AuditEntryView): string => entry.id;

  constructor() {
    void this.load();
  }

  protected selectTab(id: string): void {
    this.activeTab.set(id);
    if (id === 'domains' && this.domains().length === 0) void this.loadDomains();
    if (id === 'languages' && this.languages().length === 0) void this.loadLanguages();
    if (id === 'currencies' && this.currencies().length === 0) void this.loadCurrencies();
    if (id === 'catalog' && this.catalogResult() === null) void this.loadCatalog();
    if (id === 'payment' && this.paymentMethods().length === 0) void this.loadPaymentMethods();
    if (id === 'delivery' && this.deliveryMethods().length === 0) void this.loadDeliveryMethods();
    if (id === 'audit' && this.auditEntries().length === 0) void this.loadAudit();
  }

  // ---------------------------------------------------------------- general

  protected async save(): Promise<void> {
    if (this.busy() || !this.website) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      this.website = await this.api.update(this.websiteId, this.website.rowVersion, this.form);
      this.notifications.success('Website saved.');
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async changeStatus(status: WebsiteStatus): Promise<void> {
    if (this.busy()) return;
    if (status === 'ARCHIVED') {
      const confirmed = await this.confirmation.confirm({
        title: 'Archive this website?',
        message: 'It will stop serving storefront traffic and drop out of every active list.',
        confirmLabel: 'Archive',
        tone: 'danger',
      });
      if (!confirmed) return;
    }
    this.busy.set(true);
    this.error.set(null);
    try {
      this.website = await this.api.changeStatus(this.websiteId, status);
      this.notifications.success('Website ' + status.toLowerCase() + '.');
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  // ---------------------------------------------------------------- domains

  protected async addDomain(): Promise<void> {
    if (this.busy() || !this.newDomain.trim()) return;
    this.busy.set(true);
    try {
      await this.api.addDomain(this.websiteId, this.newDomain.trim());
      this.newDomain = '';
      this.notifications.success('Domain added.');
      await this.loadDomains();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setPrimaryDomain(domain: WebsiteDomainView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setPrimaryDomain(this.websiteId, domain.id);
      this.notifications.success('Primary domain set.');
      await this.loadDomains();
      this.website = await this.api.get(this.websiteId);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async verifyDomain(domain: WebsiteDomainView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.verifyDomain(this.websiteId, domain.id);
      this.notifications.success('Domain verified.');
      await this.loadDomains();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removeDomain(domain: WebsiteDomainView): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: 'Remove this domain?',
      message: `${domain.domain} will no longer resolve to this website.`,
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    this.busy.set(true);
    try {
      await this.api.removeDomain(this.websiteId, domain.id);
      this.notifications.success('Domain removed.');
      await this.loadDomains();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadDomains(): Promise<void> {
    this.domainsLoading.set(true);
    this.domains.set(await this.api.listDomains(this.websiteId));
    this.domainsLoading.set(false);
  }

  // ------------------------------------------------------------- languages

  protected async addLanguage(): Promise<void> {
    if (this.busy() || !this.newLanguage.trim()) return;
    this.busy.set(true);
    try {
      await this.api.addLanguage(this.websiteId, this.newLanguage.trim());
      this.newLanguage = '';
      this.notifications.success('Language added.');
      await this.loadLanguages();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setDefaultLanguage(assignment: WebsiteLanguageAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setDefaultLanguage(this.websiteId, assignment.locale);
      this.notifications.success('Default language set.');
      await this.loadLanguages();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async toggleLanguageEnabled(assignment: WebsiteLanguageAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setLanguageEnabled(this.websiteId, assignment.locale, !assignment.enabled);
      await this.loadLanguages();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removeLanguage(assignment: WebsiteLanguageAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.removeLanguage(this.websiteId, assignment.locale);
      this.notifications.success('Language removed.');
      await this.loadLanguages();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadLanguages(): Promise<void> {
    this.languagesLoading.set(true);
    this.languages.set(await this.api.listLanguages(this.websiteId));
    this.languagesLoading.set(false);
  }

  // ------------------------------------------------------------- currencies

  protected async addCurrency(): Promise<void> {
    if (this.busy() || !this.newCurrency.trim()) return;
    this.busy.set(true);
    try {
      await this.api.addCurrency(this.websiteId, this.newCurrency.trim().toUpperCase());
      this.newCurrency = '';
      this.notifications.success('Currency added.');
      await this.loadCurrencies();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setDefaultCurrency(assignment: WebsiteCurrencyAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setDefaultCurrency(this.websiteId, assignment.currency);
      this.notifications.success('Default currency set.');
      await this.loadCurrencies();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async toggleCurrencyEnabled(assignment: WebsiteCurrencyAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setCurrencyEnabled(this.websiteId, assignment.currency, !assignment.enabled);
      await this.loadCurrencies();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removeCurrency(assignment: WebsiteCurrencyAssignment): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.removeCurrency(this.websiteId, assignment.currency);
      this.notifications.success('Currency removed.');
      await this.loadCurrencies();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async loadCurrencies(): Promise<void> {
    this.currenciesLoading.set(true);
    this.currencies.set(await this.api.listCurrencies(this.websiteId));
    this.currenciesLoading.set(false);
  }

  // --------------------------------------------------------- payment methods

  protected async addPaymentMethod(): Promise<void> {
    if (this.busy() || !this.merchantAccountToAdd) return;
    this.busy.set(true);
    try {
      await this.api.addPaymentMethod(this.websiteId, this.merchantAccountToAdd);
      this.merchantAccountToAdd = '';
      this.notifications.success('Payment method added.');
      await this.loadPaymentMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setDefaultPaymentMethod(method: PaymentMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setDefaultPaymentMethod(this.websiteId, method.id);
      this.notifications.success('Default payment method set.');
      await this.loadPaymentMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async togglePaymentMethodEnabled(method: PaymentMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setPaymentMethodEnabled(this.websiteId, method.id, !method.enabled);
      await this.loadPaymentMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removePaymentMethod(method: PaymentMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.removePaymentMethod(this.websiteId, method.id);
      this.notifications.success('Payment method removed.');
      await this.loadPaymentMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected unaddedMerchantAccounts(): readonly MerchantAccountRef[] {
    const addedIds = new Set(this.paymentMethods().map(m => m.merchantAccountId));
    return this.availablePaymentMethods().filter(a => !addedIds.has(a.id));
  }

  private async loadPaymentMethods(): Promise<void> {
    this.paymentMethodsLoading.set(true);
    const [available, methods] = await Promise.all([
      this.api.availablePaymentMethods(this.websiteId),
      this.api.paymentMethods(this.websiteId),
    ]);
    this.availablePaymentMethods.set(available);
    this.paymentMethods.set(methods);
    this.paymentMethodsLoading.set(false);
  }

  // -------------------------------------------------------- delivery methods

  protected async addDeliveryMethod(): Promise<void> {
    if (this.busy() || !this.deliveryModeToAdd) return;
    this.busy.set(true);
    try {
      await this.api.addDeliveryMethod(this.websiteId, this.deliveryModeToAdd);
      this.deliveryModeToAdd = '';
      this.notifications.success('Delivery method added.');
      await this.loadDeliveryMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async setDefaultDeliveryMethod(method: DeliveryMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setDefaultDeliveryMethod(this.websiteId, method.id);
      this.notifications.success('Default delivery method set.');
      await this.loadDeliveryMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async toggleDeliveryMethodEnabled(method: DeliveryMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.setDeliveryMethodEnabled(this.websiteId, method.id, !method.enabled);
      await this.loadDeliveryMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected async removeDeliveryMethod(method: DeliveryMethodView): Promise<void> {
    this.busy.set(true);
    try {
      await this.api.removeDeliveryMethod(this.websiteId, method.id);
      this.notifications.success('Delivery method removed.');
      await this.loadDeliveryMethods();
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  protected unaddedDeliveryModes(): readonly DeliveryModeRef[] {
    const addedIds = new Set(this.deliveryMethods().map(m => m.deliveryModeId));
    return this.availableDeliveryMethods().filter(d => !addedIds.has(d.id));
  }

  private async loadDeliveryMethods(): Promise<void> {
    this.deliveryMethodsLoading.set(true);
    const [available, methods] = await Promise.all([
      this.api.availableDeliveryMethods(this.websiteId),
      this.api.deliveryMethods(this.websiteId),
    ]);
    this.availableDeliveryMethods.set(available);
    this.deliveryMethods.set(methods);
    this.deliveryMethodsLoading.set(false);
  }

  // ---------------------------------------------------------------- catalog

  protected async searchCatalog(): Promise<void> {
    this.catalogPage.set(0);
    await this.loadCatalog();
  }

  protected async goToCatalogPage(page: number): Promise<void> {
    this.catalogPage.set(page);
    await this.loadCatalog();
  }

  private async loadCatalog(): Promise<void> {
    this.catalogLoading.set(true);
    this.catalogResult.set(await this.api.catalog(this.websiteId, this.catalogPage(), this.catalogSize,
      this.catalogQuery.trim() || undefined));
    this.catalogLoading.set(false);
  }

  // ------------------------------------------------------------------- audit

  /**
   * Three of this website's earliest audit events (created/updated/status
   * changed, from Phase 1) record the website's code as entityId; every
   * event since (Phase 2 onward) records its UUID — a pre-existing
   * inconsistency across when each was written. Querying both and merging
   * client-side is simpler and lower-risk than rewriting either convention
   * this deep into the feature.
   */
  private async loadAudit(): Promise<void> {
    this.auditLoading.set(true);
    try {
      const [byCode, byId] = await Promise.all([
        this.auditApi.search({ entityType: 'WEBSITE', entityId: this.website?.code }, 0, 50),
        this.auditApi.search({ entityType: 'WEBSITE', entityId: this.websiteId }, 0, 50),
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

  private async setCatalogPublished(rows: readonly AdminPublicationRow[], publish: boolean): Promise<void> {
    await Promise.all(rows.map(row => publish
      ? this.api.publishToCatalog(this.websiteId, row.code)
      : this.api.unpublishFromCatalog(this.websiteId, row.code)));
    this.notifications.success(publish ? 'Published.' : 'Unpublished.');
    await this.loadCatalog();
  }

  // -------------------------------------------------------------------- misc

  private async load(): Promise<void> {
    this.website = await this.api.get(this.websiteId);
    this.form = this.toForm(this.website);
    this.loading.set(false);
  }

  private toForm(w: WebsiteView): WebsiteFields {
    return {
      code: w.code, name: w.name, websiteType: w.websiteType, domain: w.domain, baseUrl: w.baseUrl,
      secureUrl: w.secureUrl, defaultLocale: w.defaultLocale, defaultCurrency: w.defaultCurrency,
      country: w.country, region: w.region, timezone: w.timezone, contactEmail: w.contactEmail,
      contactPhone: w.contactPhone, logoMediaId: w.logoMediaId, faviconMediaId: w.faviconMediaId,
      seoTitle: w.seoTitle, seoDescription: w.seoDescription, checkoutEnabled: w.checkoutEnabled,
      guestCheckoutEnabled: w.guestCheckoutEnabled, customerRegistrationEnabled: w.customerRegistrationEnabled,
    };
  }

  private emptyForm(): WebsiteFields {
    return {
      code: '', name: '', websiteType: null, domain: '', baseUrl: '', secureUrl: null,
      defaultLocale: '', defaultCurrency: '', country: '', region: null, timezone: null,
      contactEmail: null, contactPhone: null, logoMediaId: null, faviconMediaId: null,
      seoTitle: null, seoDescription: null,
      checkoutEnabled: true, guestCheckoutEnabled: true, customerRegistrationEnabled: true,
    };
  }

  private reportFailure(failure: unknown): void {
    const problem = failure as { error?: { detail?: string } };
    const message = problem?.error?.detail ?? 'That action failed.';
    this.error.set(message);
    this.notifications.error(message);
  }
}
