package com.fashion.commerce.user.api;

import java.util.Collection;
import java.util.Set;

/**
 * The permissions a set of roles carries, for the security layer to authorise on.
 *
 * <p>Route rules used to name roles directly — {@code hasAnyRole("ADMIN",
 * "STORE_MANAGER")} — which made {@code role_permission} decorative: an operator
 * could grant {@code MARKET_EDIT} to a new role and nothing would change, because
 * no rule ever asked about permissions. The migrations that seed them were
 * writing to a table nothing read.
 *
 * <p>Resolved per request rather than baked into the token. A permission granted
 * or revoked while someone is signed in takes effect on their next request,
 * which is what an operator expects from a screen that says "revoke" — a claim
 * in a JWT would keep working until the token expired.
 */
public interface StaffPermissionDirectory {

    /**
     * @param roleCodes the roles on a staff token
     * @return every permission those roles hold, deduplicated. Empty for an
     *         unknown role rather than an error: a token naming a role that has
     *         since been deleted simply authorises nothing.
     */
    Set<String> permissionsFor(Collection<String> roleCodes);
}
