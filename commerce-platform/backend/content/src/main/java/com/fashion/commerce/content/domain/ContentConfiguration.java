package com.fashion.commerce.content.domain;

import com.fashion.commerce.content.api.ContentDirectory;
import com.fashion.commerce.content.api.ExternalContentDirectory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;


/**
 * Combines locally authored content with the external CMS.
 *
 * <p>The external CMS client is registered by the 3PIntegration module, under
 * the same switches read here; content only decides how the two sources
 * combine.
 */
@Configuration
class ContentConfiguration {

    /**
     * Primary because the external CMS client is itself a ContentDirectory
     * bean; every reader of content means this combined one.
     */
    @Bean
    @Primary
    ContentDirectory contentDirectory(
            ObjectProvider<ExternalContentDirectory> externalCms, JdbcTemplate jdbc, ObjectMapper json,
            @Value("${commerce.content.local-delivery-enabled:false}") boolean localEnabled,
            @Value("${commerce.content.external-pull-enabled:true}") boolean externalEnabled,
            @Value("${commerce.content.delivery-precedence:local-first}") String precedence,
            @Value("${commerce.content.provider:}") String legacyProvider) {
        // Compatibility with the original one-of-two selector. New deployments
        // should use the independent switches, which also permit both sources.
        if ("local".equalsIgnoreCase(legacyProvider)) {
            localEnabled = true;
            externalEnabled = false;
        } else if ("external".equalsIgnoreCase(legacyProvider)) {
            localEnabled = false;
            externalEnabled = true;
        }
        if (!localEnabled && !externalEnabled) {
            throw new IllegalStateException("At least one CMS delivery source must be enabled");
        }
        ContentDirectory local = localEnabled ? new LocalCmsContentDirectory(jdbc, json) : null;
        ContentDirectory external = null;
        if (externalEnabled) {
            external = externalCms.getIfAvailable();
            if (external == null) {
                // Asked for and missing is a broken deployment, not a reason to
                // serve local content silently in its place.
                throw new IllegalStateException("External CMS delivery is enabled but no "
                    + "ExternalContentDirectory is registered (is 3PIntegration on the classpath?)");
            }
        }
        return new SwitchableContentDirectory(local, external, precedence);
    }
}
