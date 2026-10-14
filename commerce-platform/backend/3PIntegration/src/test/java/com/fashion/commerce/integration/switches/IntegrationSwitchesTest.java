package com.fashion.commerce.integration.switches;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.*;

/**
 * The switches: what each setting means, that the file operators edit lists
 * every one of them, and that flipping one changes which beans exist.
 */
class IntegrationSwitchesTest {

    private static MockEnvironment env(String... pairs) {
        MockEnvironment env = new MockEnvironment();
        for (int i = 0; i < pairs.length; i += 2) env.setProperty(pairs[i], pairs[i + 1]);
        return env;
    }

    // ------------------------------------------------------------------ rules

    @Test
    @DisplayName("with nothing set, each integration is in its default state")
    void defaults() {
        MockEnvironment none = env();
        assertThat(Integration.RAZORPAY.isOn(none)).isFalse();
        assertThat(Integration.STRIPE.isOn(none)).isFalse();
        assertThat(Integration.AWS_EVENTS.isOn(none)).isFalse();
        assertThat(Integration.SEARCH_CLUSTER.isOn(none)).isFalse();
        assertThat(Integration.CAPTCHA.isOn(none)).isFalse();
        assertThat(Integration.OKTA.isOn(none)).isFalse();
        // The three that had no switch before are on, as they always were.
        assertThat(Integration.THIRD_PARTY_LOGISTICS.isOn(none)).isTrue();
        assertThat(Integration.DROP_SHIP_VENDOR.isOn(none)).isTrue();
        assertThat(Integration.S3_STORAGE.isOn(none)).isTrue();
        assertThat(Integration.HEADLESS_CMS.isOn(none)).isTrue();
    }

    @Test
    @DisplayName("true/false, on/off and yes/no all work, in any case")
    void boolean_words() {
        assertThat(Integration.STRIPE.isOn(env(Integration.STRIPE.key(), "on"))).isTrue();
        assertThat(Integration.STRIPE.isOn(env(Integration.STRIPE.key(), "YES"))).isTrue();
        assertThat(Integration.DROP_SHIP_VENDOR.isOn(
            env(Integration.DROP_SHIP_VENDOR.key(), "off"))).isFalse();
        assertThat(Integration.DROP_SHIP_VENDOR.isOn(
            env(Integration.DROP_SHIP_VENDOR.key(), "No"))).isFalse();
    }

    @Test
    @DisplayName("a value that is not a boolean stops startup instead of being read as off")
    void junk_is_refused() {
        assertThatThrownBy(() -> Integration.RAZORPAY.isOn(env(Integration.RAZORPAY.key(), "maybe")))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("the search cluster is on for opensearch or elasticsearch, off for postgres")
    void search_engine() {
        String key = Integration.SEARCH_CLUSTER.key();
        assertThat(Integration.SEARCH_CLUSTER.isOn(env(key, "opensearch"))).isTrue();
        assertThat(Integration.SEARCH_CLUSTER.isOn(env(key, "Elasticsearch"))).isTrue();
        assertThat(Integration.SEARCH_CLUSTER.isOn(env(key, "postgres"))).isFalse();
        assertThat(Integration.SEARCH_CLUSTER.isOn(env(key, "PostgreSQL"))).isFalse();
        assertThat(Integration.SEARCH_CLUSTER.isOn(env(key, ""))).isFalse();
    }

    @Test
    @DisplayName("captcha is on when a provider is named, off for none or blank")
    void captcha_provider() {
        String key = Integration.CAPTCHA.key();
        assertThat(Integration.CAPTCHA.isOn(env(key, "turnstile"))).isTrue();
        assertThat(Integration.CAPTCHA.isOn(env(key, "ReCaptcha"))).isTrue();
        assertThat(Integration.CAPTCHA.isOn(env(key, "none"))).isFalse();
        assertThat(Integration.CAPTCHA.isOn(env(key, " None "))).isFalse();
        assertThat(Integration.CAPTCHA.isOn(env(key, ""))).isFalse();
    }

    @Test
    @DisplayName("Okta single sign-on is off until switched on")
    void okta_is_opt_in() {
        assertThat(Integration.OKTA.isOn(env())).isFalse();
        assertThat(Integration.OKTA.isOn(env(Integration.OKTA.key(), "true"))).isTrue();
        assertThat(Integration.OKTA.isOn(env(Integration.OKTA.key(), "off"))).isFalse();
    }

    @Test
    @DisplayName("the older commerce.content.provider still wins over the new switch")
    void legacy_content_provider() {
        String pull = Integration.HEADLESS_CMS.key();
        assertThat(Integration.HEADLESS_CMS.isOn(env("commerce.content.provider", "external", pull, "false"))).isTrue();
        assertThat(Integration.HEADLESS_CMS.isOn(env("commerce.content.provider", "local", pull, "true"))).isFalse();
        assertThat(Integration.HEADLESS_CMS.isOn(env("commerce.content.provider", "", pull, "false"))).isFalse();
    }

    // ----------------------------------------------------------- the YAML file

    private static Properties switchFile() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("3p-integration.yml"));
        return yaml.getObject();
    }

    @Test
    @DisplayName("3p-integration.yml lists every switch, with the default the code assumes")
    void file_matches_the_code() {
        Properties file = switchFile();
        Pattern placeholder = Pattern.compile("^\\$\\{[A-Z0-9_]+:(.*)}$");
        for (Integration integration : Integration.values()) {
            String raw = file.getProperty(integration.key());
            assertThat(raw).as("%s is missing from 3p-integration.yml", integration.key()).isNotNull();

            Matcher m = placeholder.matcher(raw.trim());
            assertThat(m.matches())
                .as("%s should be an environment-overridable placeholder, was '%s'", integration.key(), raw)
                .isTrue();
            String fileDefault = m.group(1);

            // The effective state when only the file's default applies.
            MockEnvironment fromFile = env(integration.key(), fileDefault);
            assertThat(integration.isOn(fromFile))
                .as("%s: the file's default (%s) must give the state the code documents",
                    integration.key(), fileDefault)
                .isEqualTo(integration.defaultOn());
        }
    }

    @Test
    @DisplayName("the file also carries the real/mock mode for every integration")
    void file_carries_modes() {
        Properties file = switchFile();
        assertThat(file.stringPropertyNames()).contains("external-apis.default-mode",
            "external-apis.integrations.razorpay.mode", "external-apis.integrations.stripe.mode",
            "external-apis.integrations.logistics.mode", "external-apis.integrations.vendor.mode",
            "external-apis.integrations.notification.mode", "external-apis.integrations.content.mode",
            "external-apis.integrations.search.mode", "external-apis.integrations.captcha-recaptcha.mode",
            "external-apis.integrations.captcha-hcaptcha.mode",
            "external-apis.integrations.captcha-turnstile.mode",
            "external-apis.integrations.identity-okta.mode", "media.storage.provider");
    }

    // ------------------------------------------------------------------ wiring

    @Configuration
    static class Adapters {
        @Bean @ConditionalOnIntegration(Integration.STRIPE) String stripe() { return "stripe"; }
        @Bean @ConditionalOnIntegration(Integration.DROP_SHIP_VENDOR) String vendor() { return "vendor"; }
        @Bean @ConditionalOnIntegration(Integration.SEARCH_CLUSTER) String cluster() { return "cluster"; }
    }

    private final ApplicationContextRunner runner =
        new ApplicationContextRunner().withUserConfiguration(Adapters.class);

    @Test
    @DisplayName("an adapter exists only while its switch is on")
    void adapters_follow_their_switches() {
        runner.run(ctx -> assertThat(ctx).hasBean("vendor").doesNotHaveBean("stripe")
            .doesNotHaveBean("cluster"));

        runner.withPropertyValues(Integration.STRIPE.key() + "=on",
                Integration.DROP_SHIP_VENDOR.key() + "=off",
                Integration.SEARCH_CLUSTER.key() + "=opensearch")
            .run(ctx -> assertThat(ctx).hasBean("stripe").hasBean("cluster")
                .doesNotHaveBean("vendor"));
    }

    // ------------------------------------------------------------------- guard

    @Test
    @DisplayName("choosing S3 storage while S3 is off stops startup, naming both settings")
    void s3_selected_but_off() {
        assertThatThrownBy(() -> IntegrationSwitchGuard.requireConsistent(
                env("media.storage.provider", "s3", Integration.S3_STORAGE.key(), "false")))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("media.storage.provider=s3")
            .hasMessageContaining("media.storage.s3.enabled");
    }

    @Test
    @DisplayName("the consistent combinations all start")
    void consistent_combinations() {
        assertThatCode(() -> {
            IntegrationSwitchGuard.requireConsistent(env());
            IntegrationSwitchGuard.requireConsistent(env("media.storage.provider", "s3"));
            IntegrationSwitchGuard.requireConsistent(
                env("media.storage.provider", "local", Integration.S3_STORAGE.key(), "false"));
        }).doesNotThrowAnyException();
    }
}
