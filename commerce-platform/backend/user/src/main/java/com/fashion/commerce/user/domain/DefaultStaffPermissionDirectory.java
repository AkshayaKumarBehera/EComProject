package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.StaffPermissionDirectory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
class DefaultStaffPermissionDirectory implements StaffPermissionDirectory {

    /** Role code → its permissions. Evicted by {@code DefaultRoleService} on grant and revoke. */
    static final String CACHE = "security.rolePermissions";

    private final JdbcTemplate jdbc;
    private final DefaultStaffPermissionDirectory self;

    DefaultStaffPermissionDirectory(JdbcTemplate jdbc,
                                    @org.springframework.context.annotation.Lazy
                                    DefaultStaffPermissionDirectory self) {
        this.jdbc = jdbc;
        // A reference to the proxy, so the per-role lookup below is actually
        // intercepted. Calling a @Cacheable method on `this` is never cached —
        // the cache would look configured and do nothing on the hottest path in
        // the application.
        this.self = self;
    }

    @Override
    public Set<String> permissionsFor(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) return Set.of();
        Set<String> permissions = new LinkedHashSet<>();
        // Cached per role rather than per role-set: the number of roles is small
        // and fixed, while the number of distinct role *combinations* grows with
        // however operators are configured.
        for (String role : roleCodes) {
            if (role != null && !role.isBlank()) permissions.addAll(self.forRole(role));
        }
        return Set.copyOf(permissions);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CACHE, sync = true)
    public Set<String> forRole(String roleCode) {
        return Set.copyOf(jdbc.queryForList(
            "SELECT permission_code FROM role_permission WHERE role_code = ?",
            String.class, roleCode));
    }
}
