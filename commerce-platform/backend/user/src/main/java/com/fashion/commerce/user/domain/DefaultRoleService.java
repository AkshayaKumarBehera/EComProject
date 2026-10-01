package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.RoleService;
import com.fashion.commerce.user.api.StaffAudit;
import com.fashion.commerce.user.persistence.PermissionRepository;
import com.fashion.commerce.user.persistence.RoleRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
class DefaultRoleService implements RoleService {

    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final StaffAudit audit;

    DefaultRoleService(RoleRepository roles, PermissionRepository permissions, StaffAudit audit) {
        this.roles = roles;
        this.permissions = permissions;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionView> listPermissions() {
        return permissions.findAll().stream()
            .map(p -> new PermissionView(p.getCode(), p.getDescription()))
            .sorted(Comparator.comparing(PermissionView::code))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleView> listRoles() {
        return roles.findAll().stream()
            .map(this::view)
            .sorted(Comparator.comparing(RoleView::code))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoleView getRole(String code) {
        return view(require(code));
    }

    @Override
    @Transactional
    public RoleView createRole(String name, String description) {
        String code = deriveCode(name);
        if (roles.existsById(code)) {
            throw BusinessException.conflict("role.duplicate_code",
                "A role named '%s' already exists".formatted(name));
        }
        Role role = roles.save(new Role(code, name, description));
        audit.record("ROLE_CREATE", "ROLE", code, Map.of("name", name));
        return view(role);
    }

    @Override
    @Transactional
    public RoleView updateRole(String code, String name, String description) {
        Role role = require(code);
        role.rename(name, description);
        audit.record("ROLE_UPDATE", "ROLE", code, Map.of("name", name));
        return view(role);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = DefaultStaffPermissionDirectory.CACHE, allEntries = true)
    public RoleView grantPermission(String roleCode, String permissionCode) {
        Role role = require(roleCode);
        Permission permission = permissions.findById(permissionCode)
            .orElseThrow(() -> BusinessException.notFound("Permission", permissionCode));
        role.grant(permission);
        audit.record("ROLE_PERMISSION_GRANT", "ROLE", roleCode, Map.of("permission", permissionCode));
        return view(role);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = DefaultStaffPermissionDirectory.CACHE, allEntries = true)
    public RoleView revokePermission(String roleCode, String permissionCode) {
        Role role = require(roleCode);
        role.revoke(permissionCode);
        audit.record("ROLE_PERMISSION_REVOKE", "ROLE", roleCode, Map.of("permission", permissionCode));
        return view(role);
    }

    /**
     * "Regional Manager" -> {@code REGIONAL_MANAGER}. A code an administrator
     * never has to think about matching the upper-snake convention every
     * existing role (and every {@code hasRole} check) already uses.
     */
    private static String deriveCode(String name) {
        String code = name.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
        if (code.isEmpty()) {
            throw BusinessException.badRequest("role.invalid_name",
                "A role name must contain at least one letter or digit");
        }
        return code;
    }

    private Role require(String code) {
        return roles.findById(code)
            .orElseThrow(() -> BusinessException.notFound("Role", code));
    }

    private RoleView view(Role role) {
        return new RoleView(role.getCode(), role.getName(), role.getDescription(),
            role.getPermissions().stream().map(Permission::getCode).sorted().toList());
    }
}
