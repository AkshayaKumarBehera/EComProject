package com.fashion.commerce.user.api;

import java.util.List;

/**
 * Roles and the permissions they grant.
 *
 * <p>Deliberately separate from {@link StaffAuthenticationService}: that
 * service is about *who* an operator is and *which* roles they hold
 * ({@code setRoles}); this one is about what a role itself means. Neither
 * needs the other's internals.
 */
public interface RoleService {

    /** Every permission that exists — fixed, code-defined vocabulary; see {@link PermissionView}. */
    List<PermissionView> listPermissions();

    List<RoleView> listRoles();

    RoleView getRole(String code);

    /** The code is derived from the name (upper-snake-cased), not supplied by the caller. */
    RoleView createRole(String name, String description);

    RoleView updateRole(String code, String name, String description);

    RoleView grantPermission(String roleCode, String permissionCode);

    RoleView revokePermission(String roleCode, String permissionCode);

    record PermissionView(String code, String description) {}

    record RoleView(String code, String name, String description, List<String> permissionCodes) {}
}
