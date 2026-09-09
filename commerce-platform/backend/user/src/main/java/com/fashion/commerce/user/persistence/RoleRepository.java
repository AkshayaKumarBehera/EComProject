package com.fashion.commerce.user.persistence;

import com.fashion.commerce.user.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, String> {}
