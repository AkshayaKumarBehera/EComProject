package com.fashion.commerce.user.domain;

import jakarta.persistence.*;

import java.util.*;

/**
 * A named grouping of permissions, assignable to a {@code staff_user} via
 * {@code staff_role}.
 *
 * <p>{@code code} is the natural key — the same string {@code staff_role.role}
 * already stores, and the same string a route's {@code hasRole}/{@code
 * hasAnyRole} check names today. This entity is what lets an administrator
 * define a role's permissions as data; it does not yet change how any
 * existing endpoint decides who may call it — see the migration's own
 * comment for why that rewiring is deliberately separate work.
 */
@Entity
@Table(name = "role")
public class Role {

    @Id
    @Column(name = "code", length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", length = 300)
    private String description;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "role_permission",
        joinColumns = @JoinColumn(name = "role_code"),
        inverseJoinColumns = @JoinColumn(name = "permission_code"))
    private Set<Permission> permissions = new LinkedHashSet<>();

    protected Role() {}

    public Role(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Set<Permission> getPermissions() { return Collections.unmodifiableSet(permissions); }

    public void rename(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public void grant(Permission permission) { permissions.add(permission); }

    /** By code rather than by entity — every caller has the code, not a loaded {@link Permission}. */
    public void revoke(String permissionCode) {
        permissions.removeIf(p -> p.getCode().equals(permissionCode));
    }
}
