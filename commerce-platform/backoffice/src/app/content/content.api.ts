import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export type MenuStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type MenuLocation = 'HEADER' | 'FOOTER' | 'MEGA' | 'SIDEBAR';
export type LinkType = 'CATEGORY' | 'PAGE' | 'URL' | 'NONE';

/** Mirrors `MenuAdminService.ItemView`. */
export interface MenuItemView {
  readonly id: string;
  readonly parentId: string | null;
  readonly position: number;
  readonly linkType: LinkType;
  /** A category or page code, or the external URL — whichever the type calls for. */
  readonly target: string | null;
  readonly title: string | null;
  readonly openInNewTab: boolean;
  readonly icon: string | null;
  readonly active: boolean;
  readonly children: readonly MenuItemView[];
}

/** Mirrors `MenuAdminService.MenuView`. */
export interface MenuView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly location: MenuLocation;
  readonly status: MenuStatus;
  readonly storeId: string;
  readonly websiteId: string | null;
  readonly websiteMarketId: string | null;
  readonly rowVersion: number;
  readonly items: readonly MenuItemView[];
}

/** Mirrors `CmsAdminService.SlotView` — null `allowedComponentTypes` accepts anything. */
export interface SlotView {
  readonly slotCode: string;
  readonly position: number;
  readonly allowedComponentTypes: readonly string[] | null;
}

export interface TemplateView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly slots: readonly SlotView[];
}

export interface SegmentView {
  readonly id: string;
  readonly code: string;
  readonly name: string;
  readonly description: string | null;
  readonly type: 'LOCATION' | 'CUSTOMER' | 'DEVICE';
  readonly rule: Record<string, unknown>;
  readonly status: string;
}

@Injectable({ providedIn: 'root' })
export class ContentAdminApi {

  private readonly http = inject(HttpClient);

  // ------------------------------------------------------------------ menus

  menus(storeId: string): Promise<readonly MenuView[]> {
    return firstValueFrom(this.http.get<readonly MenuView[]>(
      '/admin/v1/cms/menus', { params: { storeId } }));
  }

  menu(menuId: string): Promise<MenuView> {
    return firstValueFrom(this.http.get<MenuView>(`/admin/v1/cms/menus/${menuId}`));
  }

  createMenu(storeId: string, code: string, name: string,
             location: MenuLocation): Promise<MenuView> {
    return firstValueFrom(this.http.post<MenuView>('/admin/v1/cms/menus',
      { storeId, code, name, location, expectedVersion: 0 }));
  }

  /** `expectedVersion` is the rowVersion this screen was shown; a mismatch is a 409. */
  renameMenu(menu: MenuView, name: string, location: MenuLocation): Promise<MenuView> {
    return firstValueFrom(this.http.put<MenuView>(`/admin/v1/cms/menus/${menu.id}`,
      { storeId: menu.storeId, websiteId: menu.websiteId,
        websiteMarketId: menu.websiteMarketId, code: menu.code, name, location,
        expectedVersion: menu.rowVersion }));
  }

  changeMenuStatus(menuId: string, status: MenuStatus): Promise<MenuView> {
    return firstValueFrom(this.http.patch<MenuView>(
      `/admin/v1/cms/menus/${menuId}/status`, { status }));
  }

  saveItem(menuId: string, item: {
    id?: string; parentId?: string | null; position: number; linkType: LinkType;
    target?: string | null; title?: string; locale?: string;
    openInNewTab?: boolean; icon?: string | null; active?: boolean;
  }): Promise<MenuItemView> {
    return firstValueFrom(this.http.put<MenuItemView>(
      `/admin/v1/cms/menus/${menuId}/items`, { locale: 'en-IN', ...item }));
  }

  deleteItem(menuId: string, itemId: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(
      `/admin/v1/cms/menus/${menuId}/items/${itemId}`));
  }

  // -------------------------------------------------------------- templates

  templates(): Promise<readonly TemplateView[]> {
    return firstValueFrom(this.http.get<readonly TemplateView[]>(
      '/admin/v1/cms/pages/templates'));
  }

  // --------------------------------------------------------------- segments

  segments(storeId: string): Promise<readonly SegmentView[]> {
    return firstValueFrom(this.http.get<readonly SegmentView[]>(
      '/admin/v1/cms/pages/segments', { params: { storeId } }));
  }

  createSegment(storeId: string, code: string, name: string, type: string,
                rule: Record<string, unknown>, description?: string): Promise<SegmentView> {
    return firstValueFrom(this.http.post<SegmentView>('/admin/v1/cms/pages/segments',
      { storeId, code, name, type, rule, description }));
  }
}
