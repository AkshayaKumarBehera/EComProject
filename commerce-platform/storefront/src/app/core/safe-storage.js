/**
 * `localStorage` that cannot throw.
 *
 * <p>Browser storage is not always available: private browsing, enterprise
 * policy and full quotas all make access throw rather than return null. The
 * naive shape — try/catch around a read, clean up in the catch — is worse than
 * no handler at all, because the cleanup throws from inside the catch and takes
 * the caller down with it. That is exactly how a storage failure turns into a
 * blank page.
 *
 * <p>Everything degrades to "no stored value", which for a session means signed
 * out and for a cart means a fresh bag. Both are recoverable; a crash is not.
 */
export const safeStorage = {
    read(key) {
        try {
            return globalThis.localStorage?.getItem(key) ?? null;
        }
        catch {
            return null;
        }
    },
    write(key, value) {
        try {
            globalThis.localStorage?.setItem(key, value);
        }
        catch {
            // A cart that survives only this session still works.
        }
    },
    remove(key) {
        try {
            globalThis.localStorage?.removeItem(key);
        }
        catch {
            // Nothing to do: the value is unreachable either way.
        }
    },
};
