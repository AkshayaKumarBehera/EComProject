package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.AttributeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface AttributeDefinitionRepository extends JpaRepository<AttributeDefinition, UUID> {
    Optional<AttributeDefinition> findByCode(String code);
    List<AttributeDefinition> findByIdInOrderByPositionAsc(Collection<UUID> ids);
}
