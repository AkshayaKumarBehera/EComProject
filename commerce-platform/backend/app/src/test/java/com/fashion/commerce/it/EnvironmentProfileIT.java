package com.fashion.commerce.it;

import com.fashion.commerce.shared.config.DynamicConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Forces its own context (see AbstractIntegrationTest's shared one, which
 * never sets a profile) specifically to prove application-dev.yml is not
 * just a file that exists, but one Spring actually loads and whose
 * commerce.environment.name key DynamicConfigService actually reads back —
 * the full round trip the property-file mechanism exists for.
 */
@ActiveProfiles("dev")
class EnvironmentProfileIT extends AbstractIntegrationTest {

    @Autowired DynamicConfigService config;

    @Test
    void the_dev_profile_file_is_actually_loaded() {
        assertThat(config.get("commerce.environment.name")).contains("dev");
    }
}
