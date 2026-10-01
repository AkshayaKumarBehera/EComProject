import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AdminPage } from '../admin-page.model';

export interface AttributeRequest {
  readonly type: 'OPTION' | 'TEXT' | 'NUMBER' | 'FLAG' | 'DATE';
  readonly locale?: string;
  readonly text?: string;
  readonly number?: number;
  readonly flag?: boolean;
  readonly date?: string;
  readonly optionCode?: string;
}

export interface AdminProductSummary {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly gender: string | null;
}

/** Mirrors `ProductAdminService.ProductDetails` on the backend — one call, every field a create/edit form owns. */
export interface ProductDetails {
  readonly name: string;
  readonly summary: string | null;
  readonly description: string | null;
  readonly gender: string | null;
  readonly ageGroup: string | null;
  readonly returnable: boolean;
}

/** Mirrors `ProductAdminDetail` — everything an edit form pre-fills itself with. */
export interface ProductAdminDetail extends ProductDetails {
  readonly id: string;
  readonly code: string;
  readonly status: string;
}

/** Mirrors `CategoryAdminView` — every category, any status, with every parent named. */
export interface AdminCategoryView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly description: string | null;
  readonly status: string;
  readonly position: number;
  readonly parentCodes: readonly string[];
}

/** Mirrors `VariantAdminService.AxisValueView`. */
export interface AxisValue {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly position: number;
}

/** Mirrors `VariantAdminService.AxisView`. */
export interface Axis {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly position: number;
  readonly values: readonly AxisValue[];
}

/** Mirrors `VariantOption` — one sellable SKU, axis code → value code. */
export interface Variant {
  readonly id: string;
  readonly sku: string;
  readonly axes: Readonly<Record<string, string>>;
  readonly position: number;
  readonly status: string;
}

/** Mirrors `ProductCompositionService.ProductCategoryView`. */
export interface ProductCategoryRow {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  /** A product has no catalog of its own — it is in one by virtue of this category. */
  readonly catalogCode: string;
  readonly catalogName: string;
}

/** Mirrors `ProductCompositionService.ProductReferenceView`. */
export interface ProductReferenceRow {
  readonly targetId: string;
  readonly targetCode: string;
  readonly targetName: string;
  readonly targetStatus: string;
  readonly referenceType: string;
  readonly position: number;
}

/** Mirrors `ProductAttribute` — one attribute with its current values. */
export interface ProductAttributeRow {
  readonly code: string;
  readonly name: string;
  readonly dataType: string;
  readonly unit: string | null;
  readonly facetable: boolean;
  readonly values: readonly string[];
}

/** Mirrors `CatalogStructureService.CatalogSummary` — one catalog in the platform-wide list. */
export interface CatalogSummary {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly defaultCatalog: boolean;
  readonly categoryCount: number;
  readonly productCount: number;
  /** Empty is meaningful: a catalog no store carries holds merchandise nothing can sell. */
  readonly storeCodes: readonly string[];
}

/** Mirrors `CatalogStructureService.CatalogView` — one catalog a store carries. */
export interface CatalogView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly defaultCatalog: boolean;
  readonly position: number;
  /** Every category in the catalog, at any depth. */
  readonly categoryCount: number;
  /** Distinct products reachable through them — one product in two categories counts once. */
  readonly productCount: number;
}

/** Mirrors `CatalogStructureService.CategoryNodeView`. */
export interface CatalogCategoryNode {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly position: number;
  /** Products directly in this category. Departments read 0 — products hang off the leaves. */
  readonly productCount: number;
  readonly children: readonly CatalogCategoryNode[];
}

/** Mirrors `CatalogStructureService.CategoryProductView`. */
export interface CatalogProductRow {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly brandCode: string | null;
  readonly variantCount: number;
  readonly liveInStore: boolean;
}

/** Mirrors `ProductQueryService.AdminPublicationRow` — one product's visibility in one store. */
export interface AdminPublicationRow {
  readonly productId: string;
  readonly code: string;
  readonly name: string;
  readonly status: string;
  readonly visible: boolean;
  readonly publishedAt: string | null;
}

/** Mirrors `MediaView` — one image ready to render. */
export interface GalleryItem {
  readonly mediaId: string;
  readonly storageKey: string;
  readonly url: string | null;
  readonly format: string;
  readonly width: number | null;
  readonly height: number | null;
  readonly usage: string;
  readonly fallback: boolean;
}

@Injectable({ providedIn: 'root' })
export class CatalogAdminApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/admin/v1/catalog';

  /** Every product, any status — unlike the storefront's own search, which only shows what's published. */
  list(page: number, size: number, q?: string): Promise<AdminPage<AdminProductSummary>> {
    return firstValueFrom(this.http.get<AdminPage<AdminProductSummary>>(`${this.base}/products`,
      { params: q ? { page, size, q } : { page, size } }));
  }

  one(code: string): Promise<AdminProductSummary> {
    return firstValueFrom(this.http.get<AdminProductSummary>(`${this.base}/products/${code}`));
  }

  productDetails(code: string): Promise<ProductAdminDetail> {
    return firstValueFrom(this.http.get<ProductAdminDetail>(`${this.base}/products/${code}/details`));
  }

  createProduct(code: string, details: ProductDetails): Promise<AdminProductSummary> {
    return firstValueFrom(this.http.post<AdminProductSummary>(`${this.base}/products`,
      { code, ...details }));
  }

  updateProduct(code: string, details: ProductDetails): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/products/${code}`, details));
  }

  activateProduct(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/activate`, {}));
  }

  archiveProduct(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/archive`, {}));
  }

  listCategories(): Promise<readonly AdminCategoryView[]> {
    return firstValueFrom(this.http.get<readonly AdminCategoryView[]>(`${this.base}/categories`));
  }

  /** @param catalogCode omitted lands the category in the default catalog. */
  createCategory(code: string, name: string, description: string | null,
                 parentCode: string | null,
                 catalogCode?: string | null): Promise<{ id: string }> {
    return firstValueFrom(this.http.post<{ id: string }>(`${this.base}/categories`,
      { code, name, description, parentCode, catalogCode }));
  }

  renameCategory(code: string, name: string, description: string | null): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/categories/${code}`, { name, description }));
  }

  archiveCategory(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/categories/${code}/archive`, {}));
  }

  addCategoryParent(childCode: string, parentCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(
      `${this.base}/categories/${childCode}/parents/${parentCode}`, {}));
  }

  removeCategoryParent(childCode: string, parentCode: string): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE',
      `${this.base}/categories/${childCode}/parents/${parentCode}`));
  }

  /**
   * A whole ordering, not one position.
   *
   * <p>`codes` is the menu top to bottom, and must name every active department
   * — the server rejects a partial list rather than leaving the ones left out
   * interleaved at their old positions.
   */
  orderDepartments(codes: readonly string[]): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/categories/order`, { codes }));
  }

  /** The re-scoped "Catalog Management" view — every product, any status, with its visibility in one store. */
  publications(storeCode: string, page: number, size: number,
               q?: string): Promise<AdminPage<AdminPublicationRow>> {
    const params: Record<string, string | number> = q ? { storeCode, page, size, q } : { storeCode, page, size };
    return firstValueFrom(this.http.get<AdminPage<AdminPublicationRow>>(`${this.base}/publications`, { params }));
  }

  publish(code: string, storeCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/publish`, { storeCode }));
  }

  unpublish(code: string, storeCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/unpublish`, { storeCode }));
  }

  replaceAttribute(code: string, attribute: string, request: AttributeRequest): Promise<void> {
    return firstValueFrom(this.http.put<void>(`${this.base}/products/${code}/attributes/${attribute}`, request));
  }

  addAttribute(code: string, attribute: string, request: AttributeRequest): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/attributes/${attribute}`, request));
  }

  addCategory(code: string, categoryCode: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/categories`, { categoryCode }));
  }

  registerMedia(storageKey: string, mimeType: string, width?: number, height?: number): Promise<string> {
    return firstValueFrom(this.http.post<{ mediaId: string }>(`${this.base}/media`,
      { storageKey, mimeType, width, height })).then(r => r.mediaId);
  }

  attachMedia(code: string, mediaId: string, usage: string, position: number,
              variantId?: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/media`,
      { mediaId, variantId, usage, position }));
  }

  addReference(code: string, targetCode: string, referenceType: string, position: number): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/products/${code}/references`,
      { targetCode, referenceType, position }));
  }

  removeReference(code: string, targetCode: string, referenceType: string, position: number): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE', `${this.base}/products/${code}/references`,
      { body: { targetCode, referenceType, position } }));
  }

  // ---------------------------------------------------------------- variants

  listVariantAxes(): Promise<readonly Axis[]> {
    return firstValueFrom(this.http.get<readonly Axis[]>(`${this.base}/variant-axes`));
  }

  createVariantAxis(code: string, name: string): Promise<Axis> {
    return firstValueFrom(this.http.post<Axis>(`${this.base}/variant-axes`, { code, name }));
  }

  addAxisValue(axisCode: string, code: string, name: string): Promise<AxisValue> {
    return firstValueFrom(this.http.post<AxisValue>(`${this.base}/variant-axes/${axisCode}/values`,
      { code, name }));
  }

  // ------------------------------------------------- catalog hierarchy
  //
  // Store -> catalog -> category -> product -> variant. One call per level,
  // because the screen opens a level at a time and the whole tree with its
  // products attached is the entire catalogue.

  /** Every catalog on the platform, with the storefronts carrying each. */
  allCatalogs(): Promise<readonly CatalogSummary[]> {
    return firstValueFrom(this.http.get<readonly CatalogSummary[]>('/admin/v1/catalogs'));
  }

  // ----------------------------------------------- catalog structure writes

  createCatalog(code: string, name: string): Promise<string> {
    return firstValueFrom(this.http.post<{ id: string }>('/admin/v1/catalogs', { code, name }))
      .then(r => r.id);
  }

  renameCatalog(code: string, name: string): Promise<void> {
    return firstValueFrom(this.http.put<void>(`/admin/v1/catalogs/${code}`, { name }));
  }

  /** Refused while a store still carries it, and for the default catalog. */
  archiveCatalog(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/catalogs/${code}/archive`, {}));
  }

  /** Where a category lands when its creator names no catalog. Exactly one at a time. */
  makeDefaultCatalog(code: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`/admin/v1/catalogs/${code}/default`, {}));
  }

  assignCatalogToStore(storeCode: string, catalogCode: string): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`/admin/v1/stores/${storeCode}/catalogs/${catalogCode}`, {}));
  }

  removeCatalogFromStore(storeCode: string, catalogCode: string): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE',
      `/admin/v1/stores/${storeCode}/catalogs/${catalogCode}`));
  }

  /** Moves the named category only — its children keep the catalog they are in. */
  moveCategoryToCatalog(categoryCode: string, catalogCode: string): Promise<void> {
    return firstValueFrom(this.http.patch<void>(
      `/admin/v1/categories/${categoryCode}/catalog`, { catalogCode }));
  }

  /** The catalogs this store carries. Empty is legitimate — a store need not have one. */
  catalogsForStore(storeCode: string): Promise<readonly CatalogView[]> {
    return firstValueFrom(
      this.http.get<readonly CatalogView[]>(`/admin/v1/stores/${storeCode}/catalogs`));
  }

  catalogCategories(catalogCode: string): Promise<readonly CatalogCategoryNode[]> {
    return firstValueFrom(
      this.http.get<readonly CatalogCategoryNode[]>(`/admin/v1/catalogs/${catalogCode}/categories`));
  }

  /**
   * @param storeCode decides `liveInStore`; it never narrows which products come
   *        back. Omitted from a platform-wide view, where there is no one store
   *        to be live in — `liveInStore` then reads false for everything, which
   *        is why that column is not shown there.
   */
  categoryProducts(categoryCode: string, storeCode?: string): Promise<readonly CatalogProductRow[]> {
    return firstValueFrom(this.http.get<readonly CatalogProductRow[]>(
      `/admin/v1/categories/${categoryCode}/products`,
      storeCode ? { params: { storeCode } } : {}));
  }

  // ------------------------------------------ what one product is made of
  //
  // Reads for the product edit tabs. Each of these had a write and no read,
  // which is why they used to live on a separate tools page.

  productCategories(code: string): Promise<readonly ProductCategoryRow[]> {
    return firstValueFrom(
      this.http.get<readonly ProductCategoryRow[]>(`${this.base}/products/${code}/categories`));
  }

  productReferences(code: string): Promise<readonly ProductReferenceRow[]> {
    return firstValueFrom(
      this.http.get<readonly ProductReferenceRow[]>(`${this.base}/products/${code}/references`));
  }

  productAttributes(code: string): Promise<readonly ProductAttributeRow[]> {
    return firstValueFrom(
      this.http.get<readonly ProductAttributeRow[]>(`${this.base}/products/${code}/attributes`));
  }


  listVariants(productCode: string): Promise<readonly Variant[]> {
    return firstValueFrom(this.http.get<readonly Variant[]>(`${this.base}/products/${productCode}/variants`));
  }

  createVariant(productCode: string, sku: string, ean: string | null,
                axisValues: Readonly<Record<string, string>>): Promise<Variant> {
    return firstValueFrom(this.http.post<Variant>(`${this.base}/products/${productCode}/variants`,
      { sku, ean, axisValues }));
  }

  discontinueVariant(variantId: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(`${this.base}/variants/${variantId}/discontinue`, {}));
  }

  // ------------------------------------------------------------------ media

  uploadMedia(file: File): Promise<{ mediaId: string; url: string }> {
    const body = new FormData();
    body.append('file', file, file.name);
    return firstValueFrom(this.http.post<{ mediaId: string; url: string }>(
      `${this.base}/media/upload`, body));
  }

  productGallery(productCode: string): Promise<readonly GalleryItem[]> {
    return firstValueFrom(this.http.get<readonly GalleryItem[]>(
      `${this.base}/products/${productCode}/media`));
  }

  detachMedia(productCode: string, mediaId: string): Promise<void> {
    return firstValueFrom(this.http.request<void>('DELETE',
      `${this.base}/products/${productCode}/media/${mediaId}`));
  }
}
