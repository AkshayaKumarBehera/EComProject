import { afterEach, vi } from 'vitest';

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
class InMemoryStorage implements Storage {
  private data = new Map<string, string>();

  get length(): number { return this.data.size; }
  clear(): void { this.data.clear(); }
  getItem(key: string): string | null { return this.data.get(key) ?? null; }
  key(index: number): string | null { return [...this.data.keys()][index] ?? null; }
  removeItem(key: string): void { this.data.delete(key); }
  setItem(key: string, value: string): void { this.data.set(key, String(value)); }
}

Object.defineProperty(globalThis, 'localStorage', {
  value: new InMemoryStorage(), writable: true, configurable: true,
});

/**
 * Real timers after every test, whatever the test did.
 *
 * <p>Spec files share one environment per worker (the builder's `isolate`
 * defaults to false), so one spec that turns on fake timers and never turns
 * them off makes every later spec on that worker that awaits a real timer
 * time out. Which specs those are depends on how many cores the machine has,
 * which is why it failed only on CI.
 */
afterEach(() => { vi.useRealTimers(); });
