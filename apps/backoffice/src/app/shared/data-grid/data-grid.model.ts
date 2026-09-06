/**
 * A column's cell is a formatting hook, not a template hole — `render`
 * returns a string. Any list screen with a genuinely custom cell (an
 * action button, an inline edit) is a sign that screen has outgrown the
 * generic grid for that one column, not a reason to widen this contract.
 */
export interface DataGridColumn<T> {
  readonly key: string;
  readonly label: string;
  readonly sortable?: boolean;
  readonly align?: 'start' | 'end';
  readonly render?: (row: T) => string;
  readonly cellClass?: (row: T) => string;
}

export interface DataGridSort {
  readonly key: string;
  readonly dir: 'asc' | 'desc';
}

/** Shown once a row is selected; the grid owns selection, the page owns what an action does with it. */
export interface BulkAction<T> {
  readonly label: string;
  readonly run: (selected: readonly T[]) => void | Promise<void>;
  readonly disabled?: (selected: readonly T[]) => boolean;
}
