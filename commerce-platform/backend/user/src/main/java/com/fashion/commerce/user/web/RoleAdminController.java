package com.fashion.commerce.user.web;

import com.fashion.commerce.user.api.RoleService;
import com.fashion.commerce.user.api.RoleService.PermissionView;
import com.fashion.commerce.user.api.RoleService.RoleView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Role and permission administration.
 *
 * <p>Under {@code /staff} alongside operator management, not under
 * {@code /admin/v1} — this is a staff-identity concern (who can do what),
 * not business data. Gated to {@code ADMIN} in {@code SecurityConfig} for
 * the same reason operator management is: an operator must not be able to
 * widen their own or anyone else's capabilities.
 */
@RestController
@RequestMapping("/staff")
class RoleAdminController {

    private final RoleService roles;

    RoleAdminController(RoleService roles) { this.roles = roles; }

    record CreateRoleRequest(@NotBlank String name, String description) {}
    record UpdateRoleRequest(@NotBlank String name, String description) {}

    @GetMapping("/permissions")
    List<PermissionView> permissions() {
        return roles.listPermissions();
    }

    @GetMapping("/roles")
    List<RoleView> list() {
        return roles.listRoles();
    }

    @GetMapping("/roles/{code}")
    RoleView get(@PathVariable String code) {
        return roles.getRole(code);
    }

    @PostMapping("/roles")
    RoleView create(@Valid @RequestBody CreateRoleRequest request) {
        return roles.createRole(request.name(), request.description());
    }

    @PutMapping("/roles/{code}")
    RoleView update(@PathVariable String code, @Valid @RequestBody UpdateRoleRequest request) {
        return roles.updateRole(code, request.name(), request.description());
    }

    @PostMapping("/roles/{code}/permissions/{permissionCode}")
    RoleView grant(@PathVariable String code, @PathVariable String permissionCode) {
        return roles.grantPermission(code, permissionCode);
    }

    @DeleteMapping("/roles/{code}/permissions/{permissionCode}")
    RoleView revoke(@PathVariable String code, @PathVariable String permissionCode) {
        return roles.revokePermission(code, permissionCode);
    }
}
