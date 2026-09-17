package com.fashion.commerce.store.api;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The bottom of the inheritance chain — what applies when no store, website or
 * market has an opinion.
 *
 * <p>Configuration rather than constants because "the platform default" is a
 * deployment decision: an India-only installation and a US-first one disagree
 * about the fallback currency, and neither should need a rebuild to say so.
 *
 * <p>These are genuinely last-resort values. A platform default that is not
 * supported by the resolved market is skipped like any other inherited value
 * (see {@link EffectiveCommerceConfigurationResolver}), so setting one here
 * cannot force an unsupported currency onto a market.
 */
@ConfigurationProperties(prefix = "commerce.platform")
public class PlatformCommerceDefaults {

    private String currency = "INR";
    private String language = "en-IN";
    private String country = "IN";
    private boolean guestCheckout = true;
    private boolean customerRegistration = true;
    private boolean checkoutEnabled = true;
    private int returnWindowDays = 7;

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public boolean isGuestCheckout() { return guestCheckout; }
    public void setGuestCheckout(boolean guestCheckout) { this.guestCheckout = guestCheckout; }

    public boolean isCustomerRegistration() { return customerRegistration; }
    public void setCustomerRegistration(boolean v) { this.customerRegistration = v; }

    public boolean isCheckoutEnabled() { return checkoutEnabled; }
    public void setCheckoutEnabled(boolean checkoutEnabled) { this.checkoutEnabled = checkoutEnabled; }

    public int getReturnWindowDays() { return returnWindowDays; }
    public void setReturnWindowDays(int returnWindowDays) { this.returnWindowDays = returnWindowDays; }
}
