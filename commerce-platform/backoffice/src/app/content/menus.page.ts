import { Component, ChangeDetectionStrategy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ContentAdminApi, MenuLocation, MenuStatus, MenuView } from './content.api';
import { StoresAdminApi, StoreView } from '../stores/stores.api';
import { LoadingIndicatorComponent } from '../shared/loading-indicator/loading-indicator';
import { NotificationService } from '../core/notification.service';

/**
 * Storefront menus — the header, footer and mega-menu trees.
 *
 * <p>Scoped to a store because a menu is, and the storefront resolves the most
 * specific one for a market. Picking the store first is therefore the first
 * question rather than a filter applied afterwards.
 */
@Component({
  selector: 'app-menus-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, LoadingIndicatorComponent],
  templateUrl: './menus.page.html',
  styleUrl: './content.scss',
})
export class MenusPageComponent {

  private readonly api = inject(ContentAdminApi);
  private readonly storesApi = inject(StoresAdminApi);
  private readonly notifications = inject(NotificationService);

  protected readonly stores = signal<readonly StoreView[]>([]);
  protected readonly menus = signal<readonly MenuView[]>([]);
  protected readonly selected = signal<MenuView | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);

  protected storeId = '';

  protected readonly locations: readonly MenuLocation[] = ['HEADER', 'FOOTER', 'MEGA', 'SIDEBAR'];

  /** New-menu form. */
  protected newCode = '';
  protected newName = '';
  protected newLocation: MenuLocation = 'HEADER';

  /** New-item form, for whichever menu is open. */
  protected itemType: 'CATEGORY' | 'PAGE' | 'URL' | 'NONE' = 'CATEGORY';
  protected itemTarget = '';
  protected itemTitle = '';
  protected itemParentId = '';

  constructor() {
    void this.loadStores();
  }

  private async loadStores(): Promise<void> {
    try {
      const page = await this.storesApi.list({ size: 100 });
      this.stores.set(page.data ?? []);
      const first = this.stores()[0];
      if (first) {
        this.storeId = first.id;
        await this.loadMenus();
      }
    } finally {
      this.loading.set(false);
    }
  }

  protected async loadMenus(): Promise<void> {
    if (!this.storeId) return;
    this.loading.set(true);
    try {
      this.menus.set(await this.api.menus(this.storeId));
      const open = this.selected();
      this.selected.set(open ? this.menus().find(m => m.id === open.id) ?? null : null);
    } finally {
      this.loading.set(false);
    }
  }

  protected open(menu: MenuView): void {
    this.selected.set(this.selected()?.id === menu.id ? null : menu);
    this.itemParentId = '';
  }

  protected async createMenu(): Promise<void> {
    await this.run(async () => {
      await this.api.createMenu(this.storeId, this.newCode.trim(), this.newName.trim(),
        this.newLocation);
      this.newCode = '';
      this.newName = '';
    }, 'Menu created');
  }

  /**
   * Publishing is what puts a menu's links in front of shoppers, so it is a
   * deliberate action rather than a side effect of saving an item.
   */
  protected async setStatus(menu: MenuView, status: MenuStatus): Promise<void> {
    await this.run(() => this.api.changeMenuStatus(menu.id, status),
      status === 'PUBLISHED' ? 'Menu published' : `Menu ${status.toLowerCase()}`);
  }

  protected async addItem(menu: MenuView): Promise<void> {
    await this.run(() => this.api.saveItem(menu.id, {
      parentId: this.itemParentId || null,
      position: this.nextPosition(menu, this.itemParentId || null),
      linkType: this.itemType,
      target: this.itemType === 'NONE' ? null : this.itemTarget.trim(),
      title: this.itemTitle.trim() || undefined,
    }), 'Item added').then(() => {
      this.itemTarget = '';
      this.itemTitle = '';
    });
  }

  /** Appends rather than inserting: an author adding a link means "at the end". */
  private nextPosition(menu: MenuView, parentId: string | null): number {
    const siblings = parentId
      ? this.flatten(menu).find(i => i.id === parentId)?.children ?? []
      : menu.items;
    return siblings.length;
  }

  protected flatten(menu: MenuView): readonly {
    id: string; title: string | null; linkType: string; target: string | null;
    active: boolean; depth: number; children: readonly unknown[];
  }[] {
    const out: any[] = [];
    const walk = (items: readonly any[], depth: number) => {
      for (const item of items) {
        out.push({ ...item, depth });
        walk(item.children, depth + 1);
      }
    };
    walk(menu.items, 0);
    return out;
  }

  /**
   * Items this menu carries that the storefront will not render as links.
   *
   * <p>The header has no route for a CMS page — `/p/:code` is a product — so a
   * PAGE item there renders as plain text rather than sending the shopper into
   * the catch-all route and quietly landing them on the home page.
   *
   * <p>Surfaced here rather than swallowed at render time: this is where the
   * person who configured the item can do something about it.
   */
  protected unrenderable(menu: MenuView): readonly string[] {
    if (menu.location !== 'HEADER') return [];
    return this.flatten(menu)
      .filter(item => item.active && item.linkType === 'PAGE')
      .map(item => item.title || item.target || '(untitled)');
  }

  protected async toggleActive(menu: MenuView, item: any): Promise<void> {
    await this.run(() => this.api.saveItem(menu.id, {
      id: item.id, parentId: item.parentId, position: item.position,
      linkType: item.linkType, target: item.target, title: item.title ?? undefined,
      active: !item.active,
    }), item.active ? 'Item switched off' : 'Item switched on');
  }

  protected async removeItem(menu: MenuView, itemId: string): Promise<void> {
    await this.run(() => this.api.deleteItem(menu.id, itemId), 'Item removed');
  }

  private async run(action: () => Promise<unknown>, success: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      await action();
      await this.loadMenus();
      this.notifications.success(success);
    } catch (failure: unknown) {
      const problem = failure as { error?: { detail?: string } };
      this.notifications.error(problem?.error?.detail ?? 'That did not work.');
    } finally {
      this.busy.set(false);
    }
  }
}
