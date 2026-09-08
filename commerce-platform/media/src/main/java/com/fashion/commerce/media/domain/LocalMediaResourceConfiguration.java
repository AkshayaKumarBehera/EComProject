package com.fashion.commerce.media.domain;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves whatever {@link LocalStorageProvider} writes, under {@code /media/**} —
 * the same path {@code media.url.base}'s default points at.
 *
 * <p>The real local directory is tried first; {@code classpath:/static/media/}
 * is a second location on the same handler, not a separate fallback path —
 * Spring tries each registered location in order and serves the first one
 * where the key actually resolves. That classpath location is where this
 * project's seeded placeholder photography lives; without listing it here
 * too, every pre-existing seeded product image would 404 the moment this
 * handler's more specific {@code /media/**} mapping takes priority over
 * Spring Boot's own default catch-all resource handler, which is what
 * served those placeholders before this handler existed.
 *
 * <p>Registered unconditionally at startup, but only meaningful for local
 * disk when {@code media.storage.provider=local}: a deployment using S3
 * either points {@code media.url.base}/{@code cdnUrl} at a different origin
 * entirely (this handler is simply never reached for real uploads) or, if it
 * does resolve back here, this handler still finds nothing new under a local
 * directory nothing was written to and falls through to the same placeholders.
 *
 * <p>The servlet mapping itself ({@code /media/**}) is fixed at deploy time
 * from application configuration, not the administrator-managed override —
 * static resource handlers register once, at context startup, so a runtime
 * change to {@code baseUrl}'s path segment cannot re-route an already-running
 * server. Changing the served path is a restart, same as any other
 * application-configuration change.
 */
@Configuration
class LocalMediaResourceConfiguration implements WebMvcConfigurer {

    private final MediaProperties properties;

    LocalMediaResourceConfiguration(MediaProperties properties) { this.properties = properties; }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String directory = properties.storage().local().rootDirectory();
        registry.addResourceHandler("/media/**")
            .addResourceLocations("file:" + (directory.endsWith("/") ? directory : directory + "/"),
                                  "classpath:/static/media/");
    }
}
