package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.StorageProvider;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes under {@code media.storage.local.root-directory}. Selected when
 * {@code media.storage.provider=local}; see {@link StorageProviderRegistry}
 * for how the active provider is chosen without a single line of business
 * logic ever naming this class.
 */
@Component
class LocalStorageProvider implements StorageProvider {

    private final MediaProperties properties;

    LocalStorageProvider(MediaProperties properties) { this.properties = properties; }

    @Override
    public String providerName() { return "local"; }

    @Override
    public void store(String storageKey, byte[] content, String mimeType) {
        Path target = resolve(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write media to " + target, e);
        }
    }

    @Override
    public InputStream retrieve(String storageKey) {
        try {
            return Files.newInputStream(resolve(storageKey));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read media from " + resolve(storageKey), e);
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete media at " + resolve(storageKey), e);
        }
    }

    @Override
    public boolean exists(String storageKey) {
        return Files.exists(resolve(storageKey));
    }

    @Override
    public ConnectivityResult testConnectivity() {
        Path root = Path.of(properties.storage().local().rootDirectory());
        try {
            Files.createDirectories(root);
            boolean writable = Files.isWritable(root);
            return writable
                ? new ConnectivityResult(true, "Local storage directory is writable.")
                : new ConnectivityResult(false, "Local storage directory exists but is not writable.");
        } catch (IOException e) {
            // The message never includes the resolved absolute path — an
            // administrator sees "not reachable", not this server's filesystem layout.
            return new ConnectivityResult(false, "Local storage directory could not be created or accessed.");
        }
    }

    /**
     * {@code storageKey} is always server-generated (see
     * {@code MediaValidationService.generateStorageKey}) and never contains
     * {@code ..} or an absolute path — resolving it here is safe by
     * construction, not by re-checking a client-supplied value.
     */
    private Path resolve(String storageKey) {
        return Path.of(properties.storage().local().rootDirectory(), storageKey);
    }
}
