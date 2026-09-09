package com.fashion.commerce.media.persistence;

import com.fashion.commerce.media.domain.MediaVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MediaVariantRepository extends JpaRepository<MediaVariant, UUID> {}
