package com.fashion.commerce.media.domain;

import com.fashion.commerce.media.api.MediaConfigurationService;
import com.fashion.commerce.media.api.MediaConfigurationView;
import com.fashion.commerce.media.api.StorageProvider.ConnectivityResult;
import com.fashion.commerce.media.persistence.MediaConfigurationRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Application defaults ({@link MediaProperties}) with administrator overrides
 * ({@link MediaConfiguration}) layered on top — see this class's own
 * {@link #effective()} for exactly how a field is chosen, and
 * {@link MediaConfigurationCache} for why every other reader consults the
 * cache rather than calling this service directly on every request.
 */
@Service
class DefaultMediaConfigurationService implements MediaConfigurationService {

    private final MediaConfigurationRepository repository;
    private final MediaProperties properties;
    private final MediaValidationService validation;
    private final StorageProviderRegistry storageProviders;
    private final MediaConfigurationCache cache;

    DefaultMediaConfigurationService(MediaConfigurationRepository repository, MediaProperties properties,
                                     MediaValidationService validation, StorageProviderRegistry storageProviders,
                                     MediaConfigurationCache cache) {
        this.repository = repository;
        this.properties = properties;
        this.validation = validation;
        this.storageProviders = storageProviders;
        this.cache = cache;
    }

    /**
     * No {@code @PostConstruct} warm-up: self-invoking a {@code @Transactional}
     * method from within the same bean bypasses Spring's proxy entirely (a
     * well-known AOP limitation), so a startup-time call to {@link #refresh}
     * would run outside any transaction and fail the moment it touches the
     * lazy {@code variantSettings} collection. The cache instead populates
     * itself lazily on the first real (externally-invoked, properly
     * transactional) call to {@link #effective}.
     */
    @Override
    @Transactional(readOnly = true)
    public MediaConfigurationView effective() {
        MediaConfigurationView cached = cache.get();
        return cached != null ? cached : refresh();
    }

    @Override
    public ValidationResult validate(UpdateCommand command) {
        List<String> errors = collectErrors(command);
        List<String> warnings = collectWarnings(command);
        return new ValidationResult(errors.isEmpty(), errors, warnings);
    }

    @Override
    @Transactional
    public MediaConfigurationView update(UpdateCommand command) {
        List<String> errors = collectErrors(command);
        if (!errors.isEmpty()) {
            throw BusinessException.unprocessable("media.configuration_invalid", String.join("; ", errors));
        }

        MediaConfiguration configuration = repository.findFirstByOrderByCreatedAtAsc().orElseGet(MediaConfiguration::new);
        long currentVersion = configuration.getId() == null ? 0 : configuration.getRowVersion();
        if (currentVersion != command.expectedVersion()) {
            throw BusinessException.conflict("media.configuration_conflict",
                "Media configuration was changed by someone else — reload and reapply your changes");
        }

        applyOverrides(configuration, command);
        configuration.setUpdatedBy(command.updatedBy());
        repository.save(configuration);

        return refresh();
    }

    @Override
    @Transactional(readOnly = true)
    public ConnectivityResult testConnection() {
        return storageProviders.forName(effective().storageProvider()).testConnectivity();
    }

    /** Rebuilds the effective view from the current DB row (if any) and application defaults, and refreshes the cache. */
    @Transactional(readOnly = true)
    MediaConfigurationView refresh() {
        MediaConfiguration override = repository.findFirstByOrderByCreatedAtAsc().orElse(null);
        MediaConfigurationView view = merge(override);
        cache.set(view);
        return view;
    }

    private MediaConfigurationView merge(MediaConfiguration override) {
        List<String> overridden = new ArrayList<>();

        String storageProvider = pick(override == null ? null : override.getStorageProvider(),
            properties.storage().provider(), overridden, "storageProvider");
        String baseUrl = pick(override == null ? null : override.getBaseUrl(),
            properties.url().base(), overridden, "baseUrl");
        String cdnUrl = pick(override == null ? null : override.getCdnUrl(),
            properties.url().cdn(), overridden, "cdnUrl");
        // publicBaseUrl falls back to cdn when cdn is actually set, else base —
        // computed here rather than via the property-placeholder chain the spec
        // sketches, since Spring's placeholder resolution only falls back when a
        // property is entirely absent, not merely blank (see MediaProperties.Url's javadoc).
        String defaultPublicBase = (properties.url().cdn() != null && !properties.url().cdn().isBlank())
            ? properties.url().cdn() : properties.url().base();
        String publicBaseUrl = pick(override == null ? null : override.getPublicBaseUrl(),
            defaultPublicBase, overridden, "publicBaseUrl");

        String originalPath = pick(override == null ? null : override.getOriginalPath(),
            properties.paths().original(), overridden, "originalPath");
        String thumbnailPath = pick(override == null ? null : override.getThumbnailPath(),
            properties.paths().thumbnail(), overridden, "thumbnailPath");
        String smallPath = pick(override == null ? null : override.getSmallPath(),
            properties.paths().small(), overridden, "smallPath");
        String mediumPath = pick(override == null ? null : override.getMediumPath(),
            properties.paths().medium(), overridden, "mediumPath");
        String largePath = pick(override == null ? null : override.getLargePath(),
            properties.paths().large(), overridden, "largePath");

        long maxFileSizeBytes;
        if (override != null && override.getMaxFileSizeBytes() != null) {
            maxFileSizeBytes = override.getMaxFileSizeBytes();
            overridden.add("maxFileSizeBytes");
        } else {
            maxFileSizeBytes = properties.upload().maxFileSize().toBytes();
        }

        List<String> allowedMimeTypes;
        if (override != null && override.getAllowedMimeTypes() != null && !override.getAllowedMimeTypes().isEmpty()) {
            allowedMimeTypes = override.getAllowedMimeTypes();
            overridden.add("allowedMimeTypes");
        } else {
            allowedMimeTypes = properties.upload().allowedTypes();
        }

        Map<String, MediaConfigurationView.VariantDimensions> variantSettings = new LinkedHashMap<>();
        properties.image().variants().forEach((name, dims) ->
            variantSettings.put(name, new MediaConfigurationView.VariantDimensions(dims.width(), dims.height())));
        if (override != null) {
            for (MediaVariantSetting setting : override.getVariantSettings()) {
                variantSettings.put(setting.getVariantName(),
                    new MediaConfigurationView.VariantDimensions(setting.getWidth(), setting.getHeight()));
                overridden.add("variantSettings." + setting.getVariantName());
            }
        }

        String localRootDirectory = pick(override == null ? null : override.getLocalRootDirectory(),
            properties.storage().local().rootDirectory(), overridden, "localRootDirectory");
        String s3Bucket = pick(override == null ? null : override.getS3Bucket(),
            properties.storage().s3().bucket(), overridden, "s3Bucket");
        String s3Region = pick(override == null ? null : override.getS3Region(),
            properties.storage().s3().region(), overridden, "s3Region");
        String s3EndpointOverride = pick(override == null ? null : override.getS3EndpointOverride(),
            properties.storage().s3().endpointOverride(), overridden, "s3EndpointOverride");

        return new MediaConfigurationView(
            override == null ? 0 : override.getRowVersion(),
            storageProvider, baseUrl, cdnUrl, publicBaseUrl,
            originalPath, thumbnailPath, smallPath, mediumPath, largePath,
            maxFileSizeBytes, allowedMimeTypes, variantSettings,
            localRootDirectory, s3Bucket, s3Region, s3EndpointOverride, overridden,
            override == null ? null : override.getUpdatedBy(),
            override == null ? null : override.getUpdatedAt());
    }

    private String pick(String overrideValue, String defaultValue, List<String> overridden, String fieldName) {
        if (overrideValue != null && !overrideValue.isBlank()) {
            overridden.add(fieldName);
            return overrideValue;
        }
        return defaultValue;
    }

    private void applyOverrides(MediaConfiguration configuration, UpdateCommand command) {
        Set<String> cleared = command.clearedFields() == null ? Set.of() : command.clearedFields();

        configuration.setStorageProvider(cleared.contains("storageProvider") ? null : orKeep(command.storageProvider(), configuration.getStorageProvider()));
        configuration.setBaseUrl(cleared.contains("baseUrl") ? null : orKeep(command.baseUrl(), configuration.getBaseUrl()));
        configuration.setCdnUrl(cleared.contains("cdnUrl") ? null : orKeep(command.cdnUrl(), configuration.getCdnUrl()));
        configuration.setPublicBaseUrl(cleared.contains("publicBaseUrl") ? null : orKeep(command.publicBaseUrl(), configuration.getPublicBaseUrl()));
        configuration.setOriginalPath(cleared.contains("originalPath") ? null : orKeep(command.originalPath(), configuration.getOriginalPath()));
        configuration.setThumbnailPath(cleared.contains("thumbnailPath") ? null : orKeep(command.thumbnailPath(), configuration.getThumbnailPath()));
        configuration.setSmallPath(cleared.contains("smallPath") ? null : orKeep(command.smallPath(), configuration.getSmallPath()));
        configuration.setMediumPath(cleared.contains("mediumPath") ? null : orKeep(command.mediumPath(), configuration.getMediumPath()));
        configuration.setLargePath(cleared.contains("largePath") ? null : orKeep(command.largePath(), configuration.getLargePath()));
        configuration.setMaxFileSizeBytes(cleared.contains("maxFileSizeBytes") ? null : orKeep(command.maxFileSizeBytes(), configuration.getMaxFileSizeBytes()));
        configuration.setAllowedMimeTypes(cleared.contains("allowedMimeTypes") ? null : orKeep(command.allowedMimeTypes(), configuration.getAllowedMimeTypes()));

        if (cleared.contains("variantSettings")) {
            for (String name : MediaValidationService.SUPPORTED_VARIANT_NAMES) configuration.removeVariantSetting(name);
        } else if (command.variantSettings() != null) {
            command.variantSettings().forEach((name, dims) -> configuration.putVariantSetting(name, dims.width(), dims.height()));
        }

        configuration.setLocalRootDirectory(cleared.contains("localRootDirectory") ? null
            : orKeep(command.localRootDirectory(), configuration.getLocalRootDirectory()));
        configuration.setS3Bucket(cleared.contains("s3Bucket") ? null
            : orKeep(command.s3Bucket(), configuration.getS3Bucket()));
        configuration.setS3Region(cleared.contains("s3Region") ? null
            : orKeep(command.s3Region(), configuration.getS3Region()));
        configuration.setS3EndpointOverride(cleared.contains("s3EndpointOverride") ? null
            : orKeep(command.s3EndpointOverride(), configuration.getS3EndpointOverride()));
    }

    private <T> T orKeep(T incoming, T existing) { return incoming != null ? incoming : existing; }

    private List<String> collectErrors(UpdateCommand command) {
        List<String> errors = new ArrayList<>();
        errors.addAll(validation.validateConfiguredUrl("baseUrl", command.baseUrl(), true));
        errors.addAll(validation.validateConfiguredUrl("cdnUrl", command.cdnUrl(), true));
        errors.addAll(validation.validateConfiguredUrl("publicBaseUrl", command.publicBaseUrl(), true));
        if (command.allowedMimeTypes() != null) {
            errors.addAll(validation.validateAllowedMimeTypes(command.allowedMimeTypes(), MediaValidationService.PLATFORM_MIME_ALLOWLIST));
        }
        if (command.maxFileSizeBytes() != null && command.maxFileSizeBytes() <= 0) {
            errors.add("maxFileSizeBytes must be positive");
        }
        if (command.variantSettings() != null) {
            command.variantSettings().forEach((name, dims) -> errors.addAll(
                validation.validateVariantDimensions(name, dims.width(), dims.height(), MediaValidationService.SUPPORTED_VARIANT_NAMES)));
        }
        if (command.storageProvider() != null) {
            try {
                storageProviders.forName(command.storageProvider());
            } catch (BusinessException e) {
                errors.add("'" + command.storageProvider() + "' is not a registered storage provider");
            }
        }
        // Gated on which provider is actually selected: the Backoffice form
        // submits every field's current value on every save, not just the
        // ones the admin touched, so an untouched, still-blank S3 bucket/
        // region (or local directory) sits in the command on every save
        // regardless of provider. Validating it unconditionally would reject
        // a perfectly valid "switch to local" save for having a blank S3
        // bucket the admin never meant to set, and vice versa.
        String providerForValidation = command.storageProvider() != null && !command.storageProvider().isBlank()
            ? command.storageProvider() : properties.storage().provider();

        boolean clearingLocalDirectory = command.clearedFields() != null && command.clearedFields().contains("localRootDirectory");
        if ("local".equals(providerForValidation) && command.localRootDirectory() != null && !clearingLocalDirectory) {
            errors.addAll(validation.validateLocalDirectory(command.localRootDirectory()));
        }
        boolean clearingBucket = command.clearedFields() != null && command.clearedFields().contains("s3Bucket");
        if ("s3".equals(providerForValidation) && command.s3Bucket() != null && !clearingBucket) {
            errors.addAll(validation.validateS3Bucket(command.s3Bucket()));
        }
        boolean clearingRegion = command.clearedFields() != null && command.clearedFields().contains("s3Region");
        if ("s3".equals(providerForValidation) && command.s3Region() != null && !clearingRegion) {
            errors.addAll(validation.validateS3Region(command.s3Region()));
        }
        errors.addAll(validation.validateConfiguredUrl("s3EndpointOverride", command.s3EndpointOverride(), true));
        return errors;
    }

    private List<String> collectWarnings(UpdateCommand command) {
        List<String> warnings = new ArrayList<>();
        if (command.cdnUrl() != null && command.cdnUrl().isBlank()) {
            warnings.add("No CDN is configured — media will be served directly from the base URL");
        }
        if ("local".equals(command.storageProvider())) {
            warnings.add("Local storage does not survive across instances in a multi-instance deployment");
        }
        return warnings;
    }
}
