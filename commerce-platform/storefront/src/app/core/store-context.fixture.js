import { TestBed } from '@angular/core/testing';
import { StoreContextService } from './store-context';
/**
 * Puts a resolved store in the context, the way bootstrap does.
 *
 * <p>Test-only. Without it `StoreContextService` sits at its UNRESOLVED value,
 * whose `urlPrefix` is the empty string — and every route in this application
 * begins with a `:market` segment. A component that builds a link then emits
 * `//sign-in`, and one that navigates asks for `/search`, which matches
 * `:market` and renders the home page. Neither looks like a failure at the call
 * site; both show up as a test asserting `/in/…` and receiving something that
 * merely resembles it.
 *
 * <p>Call it after {@code configureTestingModule} and before anything renders,
 * because the header builds its links on first paint.
 *
 * @param urlPrefix the store's own path segment — 'in' matches the `/in/…`
 *        routes these specs declare.
 */
export function adoptTestStore(urlPrefix = 'in') {
    TestBed.inject(StoreContextService).adopt({
        storeCode: 'IN-WEB',
        name: 'Kalā',
        themeCode: 'kala',
        urlPath: urlPrefix,
        country: 'IN',
        defaultLocale: 'en-IN',
        defaultCurrency: 'INR',
        locales: [{ code: 'en-IN', name: 'English', nativeName: 'English' }],
        currencies: [{ code: 'INR', name: 'Indian Rupee', symbol: '₹' }],
    });
}
