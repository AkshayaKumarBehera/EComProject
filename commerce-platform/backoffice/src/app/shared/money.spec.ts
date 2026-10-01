import { describe, it, expect } from 'vitest';
import { formatMoney } from './money';

/** Intl separates a currency code from the number with a non-breaking space,
 *  and which space it picks varies by ICU version. Neither is what these tests
 *  are about. */
const spaces = (text: string) => text.replace(/\s+/g, ' ');

/**
 * Money formatting.
 *
 * <p>Every screen used to carry its own formatter with `currency: 'INR'` baked
 * in, so a price list holding USD, AED and EUR rendered all of them with a rupee
 * sign — beside a Currency column saying otherwise. A wrong symbol is worse than
 * none: it is a confident, specific, incorrect claim about what something costs.
 */
describe('formatMoney', () => {

  it('uses the currency the amount is denominated in', () => {
    expect(formatMoney(35.99, 'USD')).toContain('$');
    expect(formatMoney(2999, 'INR')).toContain('₹');
  });

  it('never renders one currency with another currency’s symbol', () => {
    // The bug this replaces: ₹35.99 for a row whose Currency column said USD.
    expect(formatMoney(35.99, 'USD')).not.toContain('₹');
    expect(formatMoney(131.99, 'AED')).not.toContain('₹');
    expect(formatMoney(32.99, 'EUR')).not.toContain('₹');
  });

  it('keeps the reader’s own grouping while the symbol follows the money', () => {
    // Indian grouping, US symbol: the operator reading it is in Bengaluru, the
    // money is not.
    expect(spaces(formatMoney(1234567, 'USD'))).toBe('$12,34,567.00');
  });

  it('handles a currency with no dedicated glyph by naming it', () => {
    const shown = formatMoney(131.99, 'AED');
    expect(shown).toContain('131.99');
    expect(shown).toMatch(/AED|د\.إ/);
  });

  it('names an unrecognised but well-formed code rather than inventing a symbol', () => {
    // Intl renders an unknown ISO-shaped code as the code itself, which is
    // exactly the honest answer.
    expect(spaces(formatMoney(10, 'XYZ'))).toBe('XYZ 10.00');
  });

  it('falls back on a code Intl refuses, instead of throwing at the screen', () => {
    // Intl throws a RangeError on anything that is not three letters. Bad data
    // should not take out the row it is in.
    expect(spaces(formatMoney(10, 'DOLLARS'))).toBe('10 DOLLARS');
    expect(spaces(formatMoney(10, 'US'))).toBe('10 US');
  });

  it('falls back to a bare number when no currency is known', () => {
    expect(formatMoney(10, null)).toBe('10');
    expect(formatMoney(10, '')).toBe('10');
  });

  it('normalises a lowercase code rather than treating it as unknown', () => {
    expect(formatMoney(35.99, 'usd')).toBe(formatMoney(35.99, 'USD'));
  });
});
