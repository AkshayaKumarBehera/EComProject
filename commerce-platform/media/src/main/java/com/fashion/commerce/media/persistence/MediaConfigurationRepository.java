package com.fashion.commerce.media.persistence;

import com.fashion.commerce.media.domain.MediaConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Singleton by convention: exactly zero or one row ever exists — see {@code DefaultMediaConfigurationService}. */
public interface MediaConfigurationRepository extends JpaRepository<MediaConfiguration, UUID> {

    Optional<MediaConfiguration> findFirstByOrderByCreatedAtAsc();
}
