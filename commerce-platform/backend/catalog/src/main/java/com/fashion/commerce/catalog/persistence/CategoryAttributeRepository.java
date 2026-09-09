package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.CategoryAttribute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface CategoryAttributeRepository
        extends JpaRepository<CategoryAttribute, CategoryAttribute.Key> {

    List<CategoryAttribute> findByCategoryIdInOrderByPositionAsc(Collection<UUID> categoryIds);
}
