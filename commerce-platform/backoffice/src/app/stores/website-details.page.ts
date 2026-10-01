import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  WebsitesAdminApi, WebsiteView, WebsiteFields, WebsiteStatus,
  WebsiteDomainView, WebsiteLanguageAssignment, WebsiteCurrencyAssignment,
  MerchantAccountRef, DeliveryModeRef, PaymentMethodView, DeliveryMethodView, STOREFRONT_THEMES } from './websites.api';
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
import { MarketsAdminApi, MarketView } from '../markets/markets.api';
import { WebsiteMarketsAdminApi, WebsiteMarketView, EffectiveConfiguration,
         ReadinessReport, ConfigurationKind,
         ConfigurationView } from '../markets/website-markets.api';

const TABS: readonly TabItem[] = [
  { id: 'general', label: 'General' },
  { id: 'domains', label: 'Domain and URLs' },
  { id: 'markets', label: 'Markets' },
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

  /** Themes the storefront bundle ships; empty means inherit the store's. */
  protected readonly themes = STOREFRONT_THEMES;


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

  private readonly marketsApi = inject(MarketsAdminApi);
  private readonly websiteMarketsApi = inject(WebsiteMarketsAdminApi);

  protected readonly websiteMarkets = signal<readonly WebsiteMarketView[]>([]);
  protected readonly assignableMarkets = signal<readonly MarketView[]>([]);
  protected readonly marketsLoading = signal(false);
  protected marketToAssign = '';
  /** Keyed by websiteMarketId — loaded on demand, because each is two more calls. */
  protected readonly effective = signal<Record<string, EffectiveConfiguration>>({});
  protected readonly readiness = signal<Record<string, ReadinessReport>>({});
  protected readonly expandedMarket = signal<string | null>(null);

  /**
   * Keyed `marketId:KIND`, because one expanded market shows one kind at a time
   * but an operator switching tabs back and forth should not re-fetch what they
   * have already looked at.
   */
  protected readonly configuration = signal<Record<string, ConfigurationView>>({});
  protected readonly selectedKind = signal<ConfigurationKind>('PAYMENT_METHOD');

  /**
   * Pending checkbox state, keyed the same way.
   *
   * <p>Held apart from the loaded set so that ticking a box is not a write. The
   * three-state rule means a half-finished edit sent early would read as "this
   * market offers only these", which is a live decision about what a shopper can
   * pay with.
   */
  protected readonly draftOffered = signal<Record<string, ReadonlySet<string>>>({});

  protected readonly configurationKinds = [
    { id: 'PAYMENT_METHOD' as const, label: 'Payment' },
    { id: 'DELIVERY_METHOD' as const, label: 'Delivery' },
    { id: 'WAREHOUSE' as const, label: 'Warehouses' },
    { id: 'PROMOTION' as const, label: 'Promotions' },
  ];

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
    if (id === 'markets' && this.websiteMarkets().length === 0) void this.loadMarkets();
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

  // ---------------------------------------------------------------- markets

  private async loadMarkets(): Promise<void> {
    this.marketsLoading.set(true);
    try {
      const [assigned, all] = await Promise.all([
        this.websiteMarketsApi.list(this.websiteId),
        this.marketsApi.list(),
      ]);
      this.websiteMarkets.set(assigned);
      // Only markets not already on this website, and only ones that could
      // actually serve: assigning an archived market creates a row that can
      // never resolve.
      const taken = new Set(assigned.map(m => m.marketId));
      this.assignableMarkets.set(
        all.filter(m => !taken.has(m.id) && m.status !== 'ARCHIVED'));
    } finally {
      this.marketsLoading.set(false);
    }
  }

  protected async assignMarket(): Promise<void> {
    if (!this.marketToAssign) return;
    await this.runMarket(() => this.websiteMarketsApi.assign(this.websiteId, this.marketToAssign),
      'Market assigned.');
    this.marketToAssign = '';
  }

  protected async activateMarket(market: WebsiteMarketView): Promise<void> {
    await this.runMarket(
      () => this.websiteMarketsApi.changeStatus(this.websiteId, market.id, 'ACTIVE'),
      `${market.marketCode} activated.`);
  }

  protected async deactivateMarket(market: WebsiteMarketView): Promise<void> {
    await this.runMarket(
      () => this.websiteMarketsApi.changeStatus(this.websiteId, market.id, 'INACTIVE'),
      `${market.marketCode} deactivated.`);
  }

  protected async makeDefaultMarket(market: WebsiteMarketView): Promise<void> {
    await this.runMarket(() => this.websiteMarketsApi.setDefault(this.websiteId, market.id),
      `${market.marketCode} is now the default.`);
  }

  protected async removeMarket(market: WebsiteMarketView): Promise<void> {
    const confirmed = await this.confirmation.confirm({
      title: `Remove ${market.marketCode} from this website?`,
      message: 'Only a draft assignment can be removed; configured markets should be archived.',
      confirmLabel: 'Remove',
      tone: 'danger',
    });
    if (!confirmed) return;
    await this.runMarket(() => this.websiteMarketsApi.remove(this.websiteId, market.id),
      `${market.marketCode} removed.`);
  }

  /**
   * Expands one market and loads what it resolves to, plus whether it can go live.
   *
   * <p>On demand rather than with the list: each row costs two more calls, and an
   * operator opens one market at a time.
   */
  protected async toggleMarketDetail(market: WebsiteMarketView): Promise<void> {
    if (this.expandedMarket() === market.id) {
      this.expandedMarket.set(null);
      return;
    }
    this.expandedMarket.set(market.id);
    const [configuration, report] = await Promise.all([
      this.websiteMarketsApi.effectiveConfiguration(this.websiteId, market.id),
      this.websiteMarketsApi.readiness(this.websiteId, market.id),
    ]);
    this.effective.update(current => ({ ...current, [market.id]: configuration }));
    this.readiness.update(current => ({ ...current, [market.id]: report }));
    await this.loadConfiguration(market, this.selectedKind());
  }

  /** Inherited values are the ones an operator has not decided here. */
  protected isInherited(source: string): boolean {
    return source !== 'WEBSITE_MARKET';
  }

  // ------------------------------------------------- collection overrides

  private key(market: WebsiteMarketView, kind: ConfigurationKind): string {
    return `${market.id}:${kind}`;
  }

  protected kindLabel(kind: ConfigurationKind): string {
    return this.configurationKinds.find(k => k.id === kind)?.label.toLowerCase() ?? 'items';
  }

  protected async selectKind(market: WebsiteMarketView, kind: ConfigurationKind): Promise<void> {
    this.selectedKind.set(kind);
    await this.loadConfiguration(market, kind);
  }

  private async loadConfiguration(market: WebsiteMarketView,
                                  kind: ConfigurationKind): Promise<void> {
    const key = this.key(market, kind);
    try {
      const set = await this.websiteMarketsApi.configuration(this.websiteId, market.id, kind);
      this.configuration.update(current => ({ ...current, [key]: set }));
      // The draft starts from what is actually offered. An inherited set offers
      // everything the website does, so the boxes start ticked — which is what
      // "you are currently following the website" looks like.
      this.draftOffered.update(current => ({
        ...current,
        [key]: new Set(set.inherited
          ? set.available.map(a => a.targetId)
          : set.assigned.filter(a => a.enabled).map(a => a.targetId)),
      }));
    } catch (failure: unknown) {
      this.reportFailure(failure);
    }
  }

  protected isOffered(market: WebsiteMarketView, kind: ConfigurationKind,
                      targetId: string): boolean {
    return this.draftOffered()[this.key(market, kind)]?.has(targetId) ?? false;
  }

  protected orderOf(market: WebsiteMarketView, kind: ConfigurationKind, targetId: string): number {
    const set = this.configuration()[this.key(market, kind)];
    const assigned = set?.assigned.find(a => a.targetId === targetId);
    if (assigned) return assigned.order;
    // Not overridden yet: the position it would take, which is the order it is
    // listed in rather than a zero that looks like a real priority.
    return (set?.available.findIndex(a => a.targetId === targetId) ?? 0) + 1;
  }

  protected toggleOffered(market: WebsiteMarketView, kind: ConfigurationKind,
                          targetId: string): void {
    const key = this.key(market, kind);
    this.draftOffered.update(current => {
      const next = new Set(current[key] ?? []);
      if (next.has(targetId)) next.delete(targetId); else next.add(targetId);
      return { ...current, [key]: next };
    });
  }

  /**
   * Sends every option the website offers, each flagged on or off.
   *
   * <p>Not only the ticked ones: an override is the complete statement of what
   * this market offers, and omitting the unticked ones would leave the server
   * unable to tell "switched off" from "not mentioned".
   */
  protected async saveConfiguration(market: WebsiteMarketView): Promise<void> {
    const kind = this.selectedKind();
    const key = this.key(market, kind);
    const set = this.configuration()[key];
    if (!set) return;
    const offered = this.draftOffered()[key] ?? new Set<string>();

    await this.runConfiguration(market, kind, () =>
      this.websiteMarketsApi.setConfiguration(this.websiteId, market.id, kind,
        set.available.map((option, index) => ({
          targetId: option.targetId,
          enabled: offered.has(option.targetId),
          order: index + 1,
        }))),
      `${this.kindLabel(kind)} updated for ${market.marketCode}`);
  }

  protected async resetConfiguration(market: WebsiteMarketView): Promise<void> {
    const kind = this.selectedKind();
    await this.runConfiguration(market, kind, () =>
      this.websiteMarketsApi.resetConfiguration(this.websiteId, market.id, kind),
      `${market.marketCode} now follows this website's ${this.kindLabel(kind)}`);
  }

  /**
   * Refreshes readiness alongside the set.
   *
   * <p>Adding a payment method is usually someone clearing a readiness blocker,
   * so leaving the old report on screen would tell them their fix did not work.
   */
  private async runConfiguration(market: WebsiteMarketView, kind: ConfigurationKind,
                                 action: () => Promise<ConfigurationView>,
                                 success: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      await this.loadConfiguration(market, kind);
      const report = await this.websiteMarketsApi.readiness(this.websiteId, market.id);
      this.readiness.update(current => ({ ...current, [market.id]: report }));
      this.notifications.success(success);
    } catch (failure: unknown) {
      this.reportFailure(failure);
    } finally {
      this.busy.set(false);
    }
  }

  private async runMarket(action: () => Promise<unknown>, success: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    try {
      await action();
      // Reloaded rather than patched in memory: a status change can move the
      // default, and a stale row would show two defaults at once.
      await this.loadMarkets();
      this.expandedMarket.set(null);
      this.notifications.success(success);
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
      themeCode: w.themeCode,
      seoTitle: w.seoTitle, seoDescription: w.seoDescription, checkoutEnabled: w.checkoutEnabled,
      guestCheckoutEnabled: w.guestCheckoutEnabled, customerRegistrationEnabled: w.customerRegistrationEnabled,
    };
  }

  private emptyForm(): WebsiteFields {
    return {
      code: '', name: '', websiteType: null, domain: '', baseUrl: '', secureUrl: null,
      defaultLocale: '', defaultCurrency: '', country: '', region: null, timezone: null,
      contactEmail: null, contactPhone: null, logoMediaId: null, faviconMediaId: null,
      themeCode: null,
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
