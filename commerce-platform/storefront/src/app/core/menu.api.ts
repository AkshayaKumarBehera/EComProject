import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** Mirrors `MenuDirectory.LinkType`. */
export type MenuLinkType = 'CATEGORY' | 'PAGE' | 'URL' | 'NONE';

/** Mirrors `MenuDirectory.MenuItem`. */
export interface MenuItemDto {
  readonly id: string;
  readonly title: string;
  readonly type: MenuLinkType;
  /** A category code, a page code, or an absolute URL. Null for `NONE`. */
  readonly target: string | null;
  readonly openInNewTab: boolean;
  readonly icon: string | null;
  readonly children: readonly MenuItemDto[];
}

/** Mirrors `MenuDirectory.Menu`. */
export interface MenuDto {
  readonly code: string;
  readonly name: string;
  readonly location: string;
  readonly items: readonly MenuItemDto[];
}

/**
 * The menus a merchandiser publishes into the storefront's layout.
 *
 * <p>Fetched by slot rather than by name. The storefront's question is "what
 * goes in the header here", and the menu's code is a label someone can rename
 * in the Backoffice without meaning to empty the navigation.
 */
@Injectable({ providedIn: 'root' })
export class MenuApi {

  private readonly http = inject(HttpClient);
  private readonly base = '/storefront/v1/menus';

  /**
   * @returns null when this storefront publishes no menu into that slot, which
   *          is the ordinary case rather than a failure — most sites run on the
   *          navigation derived from their catalogue and never configure one.
   *          A real failure is rethrown, so it can be told apart from absence.
   */
  async at(location: 'HEADER' | 'FOOTER' | 'MEGA' | 'SIDEBAR'): Promise<MenuDto | null> {
    try {
      return await firstValueFrom(this.http.get<MenuDto>(`${this.base}/at/${location}`));
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 404) return null;
      throw error;
    }
  }
}
