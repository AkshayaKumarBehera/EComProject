/**
 * Indian currency formatting.
 *
 * <p>`en-IN` groups digits by lakh and crore, not by thousand: ₹1,50,099 rather
 * than ₹150,099. Using the browser's default locale would silently produce the
 * Western grouping for most visitors and look wrong to every Indian customer, so
 * the locale comes from the market rather than from the device.
 */
export function formatMoney(amount: number, currency: string, locale: string): string {
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency,
    // Apparel prices are whole rupees in practice, and trailing ".00" on every
    // tile is visual noise on a grid.
    minimumFractionDigits: 0,
    maximumFractionDigits: Number.isInteger(amount) ? 0 : 2,
  }).format(amount);
}

export function discountPercent(price: number, mrp: number | null | undefined): number | null {
  if (!mrp || mrp <= price) return null;
  return Math.round(((mrp - price) / mrp) * 100);
}
