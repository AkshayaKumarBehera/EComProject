/**
 * Minimal CSV helpers for admin export/import. Deliberately not a library:
 * every field this app writes or reads is a plain SKU, name, number or date —
 * none of it needs a general RFC 4180 state machine, just correct quoting.
 */

function escapeCell(value: unknown): string {
  const text = value === null || value === undefined ? '' : String(value);
  return /[",\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
}

/** Builds a CSV string from column headers and row objects, in header order. */
export function toCsv<T extends object>(headers: readonly (keyof T & string)[], rows: readonly T[]): string {
  const lines = [headers.join(',')];
  for (const row of rows) {
    lines.push(headers.map(h => escapeCell((row as Record<string, unknown>)[h])).join(','));
  }
  return lines.join('\n');
}

/** Triggers a browser download of the given text as a named file. */
export function downloadText(filename: string, content: string, mimeType = 'text/csv'): void {
  const blob = new Blob([content], { type: mimeType });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  anchor.click();
  URL.revokeObjectURL(url);
}

/**
 * Splits CSV text into rows of cells. Handles a quoted cell containing a
 * comma or an escaped quote; does not handle a quoted cell containing a
 * literal newline, since nothing this app imports ever needs one.
 */
export function parseCsv(text: string): string[][] {
  return text.split(/\r?\n/)
    .filter(line => line.trim().length > 0)
    .map(line => {
      const cells: string[] = [];
      let cell = '';
      let inQuotes = false;
      for (let i = 0; i < line.length; i++) {
        const ch = line[i];
        if (inQuotes) {
          if (ch === '"' && line[i + 1] === '"') { cell += '"'; i++; }
          else if (ch === '"') { inQuotes = false; }
          else { cell += ch; }
        } else if (ch === '"') {
          inQuotes = true;
        } else if (ch === ',') {
          cells.push(cell);
          cell = '';
        } else {
          cell += ch;
        }
      }
      cells.push(cell);
      return cells.map(c => c.trim());
    });
}
