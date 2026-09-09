package com.fashion.commerce.media.domain;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Binds {@code media.*}; the module owns its own configuration, per this codebase's convention. */
@Configuration
@EnableConfigurationProperties(MediaProperties.class)
class MediaModuleConfiguration {}
