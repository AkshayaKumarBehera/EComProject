package com.fashion.commerce.catalog.persistence;

import com.fashion.commerce.catalog.domain.Media;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MediaRepository extends JpaRepository<Media, UUID> {}
