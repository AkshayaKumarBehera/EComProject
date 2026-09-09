package com.fashion.commerce.billing.persistence;

import com.fashion.commerce.billing.domain.LegalEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface LegalEntityRepository extends JpaRepository<LegalEntity, UUID> {
    Optional<LegalEntity> findByCode(String code);
}
