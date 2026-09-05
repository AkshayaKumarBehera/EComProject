package com.fashion.commerce.catalog.domain;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Binds {@code commerce.media.*}; the module owns its own configuration. */
@Configuration
@EnableConfigurationProperties(MediaProperties.class)
class CatalogMediaConfiguration {}
