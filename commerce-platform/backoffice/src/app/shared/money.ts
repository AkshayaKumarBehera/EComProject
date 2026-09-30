/**
 * Formats an amount in the currency it is actually denominated in.
 *
 * <p>Exists because every screen had written its own, each with `currency:
 * 'INR'` baked in — so a price list holding USD, AED, EUR and SGD rendered all
 * of them with a rupee sign, beside a Currency column saying otherwise. A wrong
 * symbol is worse than no symbol: it is a specific, confident, incorrect claim
 * about what something costs.
 *
 * <p>The locale stays `en-IN` while the currency varies. That is deliberate:
 * grouping and digit shaping follow the person reading the screen, the symbol
 * follows the money. An operator in Bengaluru reading a US price wants
 * `$35.99`, not `₹35.99` and not a US-grouped number.
 *
 * @param currency an ISO 4217 code. An unrecognised but well-formed code comes
 *        back named rather than guessed at — `XYZ 10.00` — which `Intl` does
 *        itself. Anything `Intl` refuses outright (it throws on anything that is
 *        not three letters) falls back to the amount and the code, so bad data
 *        in one row cannot take out the screen it is on.
 */
export function formatMoney(amount: number, currency: string | null | undefined,
                            locale = 'en-IN'): string {
  const code = (currency ?? '').trim().toUpperCase();
  if (!code) return amount.toLocaleString(locale, { maximumFractionDigits: 2 });
  try {
    return new Intl.NumberFormat(locale, {
      style: 'currency', currency: code, maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    // Intl throws on a code it does not know. The amount is still worth showing.
    return `${amount.toLocaleString(locale, { maximumFractionDigits: 2 })} ${code}`;
  }
}
