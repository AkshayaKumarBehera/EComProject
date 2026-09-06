/** Matches every `Admin*Page` record on the backend — orders, returns, and any that follow. */
export interface AdminPage<T> {
  readonly items: readonly T[];
  readonly totalCount: number;
  readonly page: number;
  readonly size: number;
}
