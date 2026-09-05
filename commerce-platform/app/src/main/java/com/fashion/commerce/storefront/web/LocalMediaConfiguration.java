package com.fashion.commerce.storefront.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves product images off the local filesystem when a directory is configured.
 *
 * <p>In production these come from a CDN and this application never sees an
 * image request; serving binaries here puts image bandwidth on the same threads
 * as checkout. So the handler registers only when someone has explicitly named a
 * directory, and otherwise gets out of the way of Spring Boot's own static
 * handler, which serves the seeded placeholders from {@code static/media}.
 *
 * <p>The blank check is not defensive padding. {@code @ConditionalOnProperty}
 * counts a property set to the empty string as present, so an unset environment
 * variable with a {@code :} default registered this handler against
 * {@code file:/} and 404-ed every image on the site.
 */
@Configuration
class LocalMediaConfiguration implements WebMvcConfigurer {

    private final String directory;

    LocalMediaConfiguration(@Value("${commerce.media.local-directory:}") String directory) {
        this.directory = directory;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (directory == null || directory.isBlank()) return;
        registry.addResourceHandler("/media/**")
                .addResourceLocations("file:" + (directory.endsWith("/") ? directory : directory + "/"));
    }
}
