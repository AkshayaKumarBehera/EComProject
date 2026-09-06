package com.fashion.commerce.catalog.domain;

import com.fashion.commerce.catalog.api.MediaUploadService;
import com.fashion.commerce.catalog.api.MediaUrls;
import com.fashion.commerce.catalog.persistence.MediaRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
class DefaultMediaUploadService implements MediaUploadService {

    private final MediaRepository media;
    private final MediaUrls urls;
    private final MediaProperties properties;

    DefaultMediaUploadService(MediaRepository media, MediaUrls urls, MediaProperties properties) {
        this.media = media;
        this.urls = urls;
        this.properties = properties;
    }

    @Override
    @Transactional
    public UploadedMedia upload(String originalFilename, String contentType, byte[] content) {
        String directory = properties.localDirectory();
        if (directory == null || directory.isBlank()) {
            // The same condition LocalMediaConfiguration checks before registering
            // its /media/** handler — writing a file nobody can serve would be a
            // worse failure mode than refusing up front.
            throw BusinessException.unavailable("media.storage_not_configured",
                "No media storage directory is configured — set commerce.media.local-directory");
        }

        String storageKey = "uploads/" + UUID.randomUUID() + extensionOf(originalFilename);
        Path target = Path.of(directory, storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write uploaded media to " + target, e);
        }

        int[] dimensions = readDimensions(content);
        Media saved = media.save(new Media(storageKey, contentType,
            dimensions[0] < 0 ? null : dimensions[0], dimensions[1] < 0 ? null : dimensions[1]));
        return new UploadedMedia(saved.getId(), urls.urlFor(storageKey));
    }

    private String extensionOf(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot);
    }

    /** Best-effort: a non-image upload (or a format ImageIO cannot decode) still stores fine, just without dimensions. */
    private int[] readDimensions(byte[] content) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            return image == null ? new int[]{-1, -1} : new int[]{image.getWidth(), image.getHeight()};
        } catch (IOException e) {
            return new int[]{-1, -1};
        }
    }
}
