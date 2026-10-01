"use strict";
/**
 * Test environment setup.
 *
 * <p>The jsdom instance this builder provides exposes a `localStorage` object
 * that is missing most of its methods, so anything touching storage blows up in
 * a way that says nothing about the code under test. A real in-memory
 * implementation is installed here instead.
 *
 * <p>Note that the production code does not rely on this: `safeStorage` already
 * degrades when storage is unavailable, which is a real browser condition
 * (private mode, enterprise policy, full quota). This makes the *tests*
 * meaningful, rather than making the app work.
 */
class InMemoryStorage {
    data = new Map();
    get length() { return this.data.size; }
    clear() { this.data.clear(); }
    getItem(key) { return this.data.get(key) ?? null; }
    key(index) { return [...this.data.keys()][index] ?? null; }
    removeItem(key) { this.data.delete(key); }
    setItem(key, value) { this.data.set(key, String(value)); }
}
Object.defineProperty(globalThis, 'localStorage', {
    value: new InMemoryStorage(), writable: true, configurable: true,
});
