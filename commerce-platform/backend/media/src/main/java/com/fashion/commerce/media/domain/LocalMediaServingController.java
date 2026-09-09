package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;

import java.net.URLConnection;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Serves whatever {@link LocalStorageProvider} writes, under {@code /media/**} —
 * the same path {@code media.url.base}'s default points at.
 *
 * <p>A real {@code @RestController} rather than a
 * {@code WebMvcConfigurer.addResourceHandlers} registration on purpose:
 * Spring's static resource handlers bind their file-system location once, at
 * context startup, and cannot be repointed afterward — which would silently
 * defeat the whole point of an administrator-editable local storage
 * directory (see {@code MediaConfigurationView}'s own javadoc on why that
 * field exists at all). This controller re-reads
 * {@link LocalStorageProvider#rootDirectory()} — itself always the current
 * effective, cache-backed value — on every single request, so a Media
 * Settings save is visible to the very next request with no restart.
 *
 * <p>The local directory is tried first; {@code classpath:/static/media/} is
 * the fallback — this project's seeded placeholder photography lives there,
 * and without this fallback every pre-existing seeded product image would
 * 404 the moment this handler's mapping takes priority over Spring Boot's
 * own default catch-all resource handler.
 *
 * <p>The seeded catalog photography under {@code classpath:/static/media/catalog/}
 * predates this session's {@code originalPath}/variant-name convention
 * entirely — it was authored flat (e.g. {@code catalog/foo-grid.jpg}) back
 * when a much simpler URL scheme built URLs directly from a bare storage
 * key, and {@code home.data.ts} on the storefront still references some of
 * those same files by that exact flat path, bypassing {@code MediaUrlResolver}
 * altogether for the homepage's category tiles. Moving the files to live
 * under an {@code original/} classpath segment would fix the catalog-page
 * lookup (which does go through the resolver, and does add that segment)
 * only by breaking the homepage's hardcoded one. Trying the classpath
 * lookup a second time with a leading {@code {originalPath}/} segment
 * stripped resolves both without touching either consumer.
 *
 * <p>Known, disclosed simplification: this streams the whole file on every
 * request rather than supporting HTTP byte-range requests (206 Partial
 * Content) the way Spring's own {@code ResourceHttpRequestHandler} does —
 * fine for images, a real limitation for scrubbing through a large video.
 * Adding range support is a separate, larger piece of work.
 */
@RestController
class LocalMediaServingController {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final LocalStorageProvider localStorage;
    private final ResourceLoader resourceLoader;
    private final MediaProperties properties;
    private final MediaConfigurationCache cache;

    LocalMediaServingController(LocalStorageProvider localStorage, ResourceLoader resourceLoader,
                                MediaProperties properties, MediaConfigurationCache cache) {
        this.localStorage = localStorage;
        this.resourceLoader = resourceLoader;
        this.properties = properties;
        this.cache = cache;
    }

    @GetMapping("/media/**")
    ResponseEntity<Resource> serve(HttpServletRequest request) {
        String requestedPath = extractWildcardPath(request);
        if (requestedPath == null || requestedPath.isBlank()) return ResponseEntity.notFound().build();

        Resource local = resolveLocal(requestedPath);
        if (local != null && local.exists() && local.isReadable()) return respond(local, requestedPath);

        Resource classpath = resourceLoader.getResource("classpath:/static/media/" + requestedPath);
        if (classpath.exists() && classpath.isReadable()) return respond(classpath, requestedPath);

        String originalPrefix = originalPathSegment() + "/";
        if (requestedPath.startsWith(originalPrefix)) {
            Resource legacyClasspath = resourceLoader.getResource(
                "classpath:/static/media/" + requestedPath.substring(originalPrefix.length()));
            if (legacyClasspath.exists() && legacyClasspath.isReadable()) return respond(legacyClasspath, requestedPath);
        }

        return ResponseEntity.notFound().build();
    }

    private String originalPathSegment() {
        MediaConfigurationView effective = cache.get();
        String override = effective != null ? effective.originalPath() : null;
        return (override != null && !override.isBlank()) ? override : properties.paths().original();
    }

    /**
     * {@code PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE} is relative to the
     * servlet mapping, not to this controller's own {@code /media/**}
     * pattern — with the dispatcher servlet mapped at {@code /}, it hands
     * back the *entire* path, {@code /media} prefix included. Only
     * {@link AntPathMatcher#extractPathWithinPattern} yields just the part
     * matched by {@code **}. Getting this wrong doesn't throw: an unstripped
     * leading {@code /media/...} looks like an absolute path to
     * {@link Path#resolve}, which then discards the storage root entirely
     * and silently 404s on every request — exactly the bug this method exists
     * to prevent.
     */
    private String extractWildcardPath(HttpServletRequest request) {
        String pattern = (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String pathWithinMapping = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);
        if (pattern == null || pathWithinMapping == null) return null;
        return PATH_MATCHER.extractPathWithinPattern(pattern, pathWithinMapping);
    }

    /**
     * The request path is, unlike a stored asset's own storage key, not
     * server-generated — a caller controls everything after {@code /media/}.
     * Resolving and normalizing before checking {@code startsWith} the root
     * is what actually closes path traversal here, not merely a string check
     * on the raw request path. Stripping a leading slash first is defense in
     * depth: {@link Path#resolve} treats an argument that looks absolute as
     * a replacement for the root rather than a suffix of it.
     */
    private Resource resolveLocal(String requestedPath) {
        try {
            String relative = requestedPath.startsWith("/") ? requestedPath.substring(1) : requestedPath;
            Path root = Path.of(localStorage.rootDirectory()).toAbsolutePath().normalize();
            Path candidate = root.resolve(relative).normalize();
            if (!candidate.startsWith(root)) return null;
            return new org.springframework.core.io.FileSystemResource(candidate);
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private ResponseEntity<Resource> respond(Resource resource, String path) {
        return ResponseEntity.ok()
            .contentType(detectContentType(path))
            .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
            .body(resource);
    }

    private MediaType detectContentType(String path) {
        String guess = URLConnection.guessContentTypeFromName(path);
        return guess != null ? MediaType.parseMediaType(guess) : MediaType.APPLICATION_OCTET_STREAM;
    }
}
