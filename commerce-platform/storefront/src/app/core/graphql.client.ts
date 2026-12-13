import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

/** One error from a GraphQL response, as the server sends it. */
export interface GraphQlErrorItem {
  readonly message: string;
  readonly path?: readonly (string | number)[];
  readonly extensions?: {
    /** NOT_FOUND, BAD_REQUEST, UNAUTHORIZED, FORBIDDEN or INTERNAL_ERROR. */
    readonly classification?: string;
    /** The same stable code a REST problem response carries. */
    readonly code?: string;
  };
}

/**
 * A GraphQL response that carried errors.
 *
 * <p>Thrown rather than returned so a page's existing `catch` treats it exactly
 * as it treated a failed REST call: GraphQL answers 200 with an `errors` array,
 * and a caller that only looked at `data` would render a half-empty page.
 */
export class GraphQlError extends Error {

  /**
   * The same shape a failed REST call exposes (`error.detail`, `error.code`),
   * so code written against problem responses keeps working: the cart's
   * "that size just sold out" message and its retry on an expired cart read
   * exactly these two fields.
   */
  readonly error: { readonly detail: string; readonly code?: string };

  constructor(readonly errors: readonly GraphQlErrorItem[]) {
    super(errors.map(e => e.message).join('; '));
    this.name = 'GraphQlError';
    this.error = { detail: errors[0]?.message ?? this.message, code: errors[0]?.extensions?.code };
  }

  /** The first error's classification, e.g. NOT_FOUND. */
  get classification(): string | undefined {
    return this.errors[0]?.extensions?.classification;
  }

  /** The first error's business code, e.g. order.empty_cart. */
  get code(): string | undefined {
    return this.errors[0]?.extensions?.code;
  }
}

/**
 * The storefront's GraphQL endpoint.
 *
 * <p>Requests go to `/graphql`, so the same interceptors add the store context
 * headers and, when signed in, the shopper's token, exactly as they do for
 * `/storefront` calls.
 */
@Injectable({ providedIn: 'root' })
export class GraphQlClient {

  private readonly http = inject(HttpClient);

  async request<T>(query: string, variables: Record<string, unknown> = {}): Promise<T> {
    const body = await firstValueFrom(this.http.post<{
      data?: T | null;
      errors?: GraphQlErrorItem[];
    }>('/graphql', { query, variables }));
    if (body.errors?.length) throw new GraphQlError(body.errors);
    return body.data as T;
  }
}

/** Turns `[{ key, value }]` pairs from the API back into a lookup object. */
export function toRecord<V>(pairs: readonly { key: string; value: V }[] | null | undefined): Record<string, V> {
  const record: Record<string, V> = {};
  for (const { key, value } of pairs ?? []) record[key] = value;
  return record;
}

/**
 * Facet selections as the API's `AttributeFilter` list. An attribute whose
 * values were all unticked is dropped rather than sent empty.
 */
export function toFilters(
    filters: Readonly<Record<string, readonly string[]>>): { code: string; values: string[] }[] {
  return Object.entries(filters)
    .filter(([, values]) => values.length > 0)
    .map(([code, values]) => ({ code, values: [...values] }));
}
