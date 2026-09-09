package com.fashion.commerce.media.persistence;

import com.fashion.commerce.media.domain.MediaAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

/** {@link JpaSpecificationExecutor} backs the Media Library's search/filter — see {@code DefaultMediaAssetService}. */
public interface MediaAssetRepository extends JpaRepository<MediaAsset, UUID>, JpaSpecificationExecutor<MediaAsset> {}
