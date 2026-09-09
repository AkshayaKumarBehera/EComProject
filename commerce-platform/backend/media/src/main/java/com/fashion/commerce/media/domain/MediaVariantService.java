package com.fashion.commerce.media.domain;

import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Optional;

/**
 * Resizes a decoded raster image with {@code java.awt}/{@code javax.imageio}
 * — no image-processing library, since the codebase already reads dimensions
 * this way (the pre-refactor {@code DefaultMediaUploadService} did too) and
 * nothing here needs more than a bilinear scale.
 *
 * <p>Real limitation, disclosed rather than silently swallowed: the JDK's
 * bundled ImageIO plugins can decode JPEG/PNG/GIF/BMP but not WebP or SVG.
 * {@link #generate} returns empty for either — the asset still serves its
 * original bytes for that variant (see {@code MediaAsset#rendering}), it
 * simply never gets a resized derivative. Closing this gap means adding a
 * WebP-capable ImageIO plugin (e.g. TwelveMonkeys), a real but separate
 * dependency decision this refactor does not make unilaterally.
 */
@Service
class MediaVariantService {

    record GeneratedVariant(byte[] content, int width, int height) {}

    /** Empty when the source format cannot be decoded by the JDK's own ImageIO plugins (WebP, SVG). */
    Optional<GeneratedVariant> generate(byte[] original, int targetWidth, int targetHeight) {
        String formatName;
        BufferedImage source;
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {
            if (iis == null) return Optional.empty();
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) return Optional.empty();
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis);
                formatName = reader.getFormatName();
                source = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read image for variant generation", e);
        }
        if (source == null) return Optional.empty();

        BufferedImage scaled = scaleToFit(source, targetWidth, targetHeight);
        return Optional.of(new GeneratedVariant(encode(scaled, formatName), scaled.getWidth(), scaled.getHeight()));
    }

    /**
     * Preserves aspect ratio, fitting within the target box — never crops
     * and never upscales past the source's own resolution.
     */
    private BufferedImage scaleToFit(BufferedImage source, int targetWidth, int targetHeight) {
        double scale = Math.min(
            Math.min(1.0, (double) targetWidth / source.getWidth()),
            Math.min(1.0, (double) targetHeight / source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));

        BufferedImage result = new BufferedImage(width, height, imageType(source));
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    private int imageType(BufferedImage source) {
        return source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
    }

    private byte[] encode(BufferedImage image, String formatName) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, formatName, out)) {
                throw new IllegalStateException("No ImageIO writer available for format " + formatName);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not encode generated variant", e);
        }
    }
}
