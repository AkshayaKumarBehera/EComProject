import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CatalogAdminApi, AttributeRequest, AdminProductSummary } from './catalog.api';
import { ProductApi, ProductDetail } from '../../features/product/product.api';
import { AdminPage } from '../admin-page.model';
import { PagerComponent } from '../../shared/pager/pager';

type AttrType = AttributeRequest['type'];

/**
 * A merchandiser's toolbench: browse every product regardless of publish
 * state, then act on one at a time. The browser lists from the admin's own
 * read side; the "look up" preview underneath still goes through the public
 * storefront API for the richer detail (variants, gallery, current price) —
 * that one only resolves published products, which is why the browser exists
 * at all rather than leaving this as a bare code field.
 */
@Component({
  selector: 'app-catalog-admin-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, PagerComponent],
  templateUrl: './catalog.page.html',
  styleUrl: './catalog.page.scss',
})
export class CatalogAdminPageComponent {

  private readonly api = inject(CatalogAdminApi);
  private readonly products = inject(ProductApi);

  protected searchTerm = '';
  protected readonly page = signal(0);
  protected readonly size = 20;
  protected readonly browse = signal<AdminPage<AdminProductSummary> | null>(null);

  protected productCode = '';
  protected readonly lookedUp = signal<ProductDetail | null>(null);
  protected readonly status = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected storeCode = 'IN-WEB';

  protected attrType: AttrType = 'TEXT';
  protected attrName = '';
  protected attrLocale = '';
  protected attrText = '';
  protected attrNumber: number | null = null;
  protected attrFlag = false;
  protected attrDate = '';
  protected attrOptionCode = '';
  protected attrReplace = true;

  protected categoryCode = '';

  protected mediaStorageKey = '';
  protected mediaMimeType = 'image/jpeg';
  protected mediaWidth: number | null = null;
  protected mediaHeight: number | null = null;
  protected mediaUsage = 'grid';
  protected mediaPosition = 0;
  protected mediaVariantId = '';

  protected refTargetCode = '';
  protected refType = 'COMPLETE_THE_LOOK';
  protected refPosition = 0;

  constructor() {
    void this.search();
  }

  protected async search(): Promise<void> {
    this.browse.set(await this.api.list(this.page(), this.size, this.searchTerm.trim() || undefined));
  }

  protected async goTo(page: number): Promise<void> {
    this.page.set(page);
    await this.search();
  }

  protected select(product: AdminProductSummary): void {
    this.productCode = product.code;
    void this.lookUp();
  }

  protected async lookUp(): Promise<void> {
    if (!this.productCode.trim()) return;
    this.error.set(null);
    try {
      this.lookedUp.set(await this.products.detail(this.productCode.trim()));
    } catch {
      // Draft and archived products 404 on the public endpoint — expected,
      // not a real failure. The browse row already confirmed the code exists.
      this.lookedUp.set(null);
    }
  }

  protected async publish(): Promise<void> {
    await this.run(() => this.api.publish(this.code(), this.storeCode.trim()), 'Published.');
  }

  protected async unpublish(): Promise<void> {
    await this.run(() => this.api.unpublish(this.code(), this.storeCode.trim()), 'Unpublished.');
  }

  protected async submitAttribute(): Promise<void> {
    const request: AttributeRequest = {
      type: this.attrType,
      locale: this.attrLocale.trim() || undefined,
      text: this.attrType === 'TEXT' ? this.attrText : undefined,
      number: this.attrType === 'NUMBER' ? this.attrNumber ?? undefined : undefined,
      flag: this.attrType === 'FLAG' ? this.attrFlag : undefined,
      date: this.attrType === 'DATE' ? this.attrDate : undefined,
      optionCode: this.attrType === 'OPTION' ? this.attrOptionCode : undefined,
    };
    const action = this.attrReplace
      ? () => this.api.replaceAttribute(this.code(), this.attrName.trim(), request)
      : () => this.api.addAttribute(this.code(), this.attrName.trim(), request);
    await this.run(action, this.attrReplace ? 'Attribute replaced.' : 'Attribute value added.');
  }

  protected async submitCategory(): Promise<void> {
    await this.run(() => this.api.addCategory(this.code(), this.categoryCode.trim()), 'Category added.');
  }

  protected async submitMedia(): Promise<void> {
    await this.run(async () => {
      const mediaId = await this.api.registerMedia(this.mediaStorageKey.trim(), this.mediaMimeType.trim(),
        this.mediaWidth ?? undefined, this.mediaHeight ?? undefined);
      await this.api.attachMedia(this.code(), mediaId, this.mediaUsage.trim(), this.mediaPosition,
        this.mediaVariantId.trim() || undefined);
    }, 'Media registered and attached.');
  }

  protected async submitAddReference(): Promise<void> {
    await this.run(() => this.api.addReference(this.code(), this.refTargetCode.trim(),
      this.refType.trim(), this.refPosition), 'Reference added.');
  }

  protected async submitRemoveReference(): Promise<void> {
    await this.run(() => this.api.removeReference(this.code(), this.refTargetCode.trim(),
      this.refType.trim(), this.refPosition), 'Reference removed.');
  }

  private code(): string {
    return this.productCode.trim();
  }

  private async run(action: () => Promise<void>, confirmation: string): Promise<void> {
    if (!this.code() || this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.status.set(null);
    try {
      await action();
      this.status.set(confirmation);
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.error.set(problem?.error?.detail ?? 'That action failed.');
    } finally {
      this.busy.set(false);
    }
  }
}
