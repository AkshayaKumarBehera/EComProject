package com.fashion.commerce.integration.switches;

import org.springframework.core.env.Environment;

import java.util.Locale;

/**
 * Every third-party integration that can be switched on or off, and how.
 *
 * <p>The single definition of each integration's switch: the property that
 * controls it, its default, and the rule that reads it. {@code @ConditionalOnIntegration}
 * decides whether an adapter's beans exist from here, the startup report prints
 * from here, and {@code 3p-integration.yml} — the file operators edit — is
 * checked against it by a test, so the three cannot drift apart.
 *
 * <p>The properties keep the names they had before this file existed
 * ({@code commerce.payment.razorpay.enabled}, {@code commerce.search.engine}…),
 * so a deployment's existing environment variables and overrides still work.
 * Only the three that had no switch at all are new, and they default to on —
 * what they did before.
 *
 * <p>Switching off removes the adapter, not the business capability: payment
 * still has its stub gateway, sales its own warehouses, media local storage,
 * search PostgreSQL, content its local authoring, and events the local outbox.
 * Asking for something that is off fails loudly (a 422 or 503 naming it), never
 * with a quiet fallback that pretends the third party answered.
 */
public enum Integration {

    RAZORPAY("razorpay", "commerce.payment.razorpay.enabled", false),
    STRIPE("stripe", "commerce.payment.stripe.enabled", false),
    THIRD_PARTY_LOGISTICS("3PL courier", "commerce.fulfilment.third-party-logistics.enabled", true),
    DROP_SHIP_VENDOR("drop-ship vendor", "commerce.fulfilment.drop-ship-vendor.enabled", true),
    HEADLESS_CMS("headless CMS", "commerce.content.external-pull-enabled", true) {
        /** The older one-of-two {@code commerce.content.provider} still wins when set. */
        @Override public boolean isOn(Environment environment) {
            String legacy = environment.getProperty("commerce.content.provider", "")
                .trim().toLowerCase(Locale.ROOT);
            if ("external".equals(legacy)) return true;
            if ("local".equals(legacy)) return false;
            return super.isOn(environment);
        }
    },
    CAPTCHA("captcha", "commerce.captcha.provider", false) {
        /** On when a provider is named: anything but blank or {@code none}. */
        @Override public boolean isOn(Environment environment) {
            String provider = environment.getProperty(key(), "none").trim().toLowerCase(Locale.ROOT);
            return !provider.isEmpty() && !provider.equals("none");
        }
    },
    OKTA("Okta staff SSO", "commerce.identity.okta.enabled", false),
    S3_STORAGE("Amazon S3 media storage", "media.storage.s3.enabled", true),
    AWS_EVENTS("AWS SNS/SQS events", "commerce.events.aws.enabled", false),
    SEARCH_CLUSTER("OpenSearch/Elasticsearch", "commerce.search.engine", false) {
        /** On when the engine is anything but PostgreSQL. */
        @Override public boolean isOn(Environment environment) {
            String engine = environment.getProperty(key(), "postgres").trim().toLowerCase(Locale.ROOT);
            return !engine.isEmpty() && !engine.equals("postgres") && !engine.equals("postgresql");
        }
    };

    private final String label;
    private final String key;
    private final boolean defaultOn;

    Integration(String label, String key, boolean defaultOn) {
        this.label = label;
        this.key = key;
        this.defaultOn = defaultOn;
    }

    public String label() { return label; }

    /** The property that controls this integration. */
    public String key() { return key; }

    public boolean defaultOn() { return defaultOn; }

    /**
     * Whether the integration is switched on.
     *
     * <p>A boolean property, so {@code true/false}, {@code on/off} and
     * {@code yes/no} all work. Anything else stops startup rather than being
     * read as off.
     */
    public boolean isOn(Environment environment) {
        return environment.getProperty(key, Boolean.class, defaultOn);
    }
}
