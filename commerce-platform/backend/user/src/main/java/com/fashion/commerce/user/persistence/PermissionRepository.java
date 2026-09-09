package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionRepository extends JpaRepository<Permission, String> {}
