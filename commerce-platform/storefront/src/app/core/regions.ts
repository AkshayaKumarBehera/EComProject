import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** A state, province or emirate. `code` is what is sent; `name` what is shown. */
export interface Region {
  readonly code: string;
  readonly name: string;
}

/**
 * The regions of a country, from the same list tax rates are keyed on — so the
 * state a customer picks is exactly the one a regional rate names.
 *
 * Cached per country for the session: the list is reference data, and the
 * address form asks for it every time the country changes.
 */
@Injectable({ providedIn: 'root' })
export class RegionsService {
  private readonly http = inject(HttpClient);
  private readonly cache = new Map<string, Promise<readonly Region[]>>();

  /** Empty for a country with no regions, and on failure — the form then takes free text. */
  regionsOf(country: string): Promise<readonly Region[]> {
    const key = country.toUpperCase();
    let found = this.cache.get(key);
    if (!found) {
      found = firstValueFrom(
        this.http.get<readonly Region[]>(`/storefront/v1/countries/${key}/regions`))
        .catch(() => { this.cache.delete(key); return [] as readonly Region[]; });
      this.cache.set(key, found);
    }
    return found;
  }
}
