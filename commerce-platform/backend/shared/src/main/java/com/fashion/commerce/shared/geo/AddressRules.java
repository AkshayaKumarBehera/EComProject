package com.fashion.commerce.shared.geo;

import com.fashion.commerce.shared.error.BusinessException;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What a delivery address must look like, by the country it is in.
 *
 * <p>India keeps exactly the rules it always had — a 10-digit mobile, a 6-digit
 * PIN and a GST state code, which the tax position is derived from. Every other
 * country is checked against its own postcode shape, because an address that
 * passed only the Indian checks is how a France order was accepted with a
 * Kolkata address.
 *
 * <p>Countries this platform does not sell to yet fall back to a loose shape
 * rather than being refused: the cart-country check already stops an order to a
 * country the cart was not priced for, so the fallback only ever applies to a
 * market someone deliberately opened.
 *
 * <p>Format only. Whether a region is one this country actually has is
 * {@link RegionDirectory}'s question, because it needs the database.
 */
public final class AddressRules {

    public static final String INDIA = "IN";

    private static final Pattern IN_PHONE = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern IN_PIN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final Pattern IN_STATE = Pattern.compile("^[0-9]{2}$");

    /** E.164-ish: digits with the separators people actually type. Column is 20 wide. */
    private static final Pattern INTL_PHONE = Pattern.compile("^\\+?[0-9][0-9 ()-]{5,18}$");
    private static final Pattern ANY_POSTCODE = Pattern.compile("^[A-Za-z0-9 -]{2,10}$");

    private static final Map<String, Pattern> POSTCODES = Map.of(
        "FR", Pattern.compile("^[0-9]{5}$"),
        "DE", Pattern.compile("^[0-9]{5}$"),
        "US", Pattern.compile("^[0-9]{5}(-[0-9]{4})?$"),
        "SG", Pattern.compile("^[0-9]{6}$"),
        "AU", Pattern.compile("^[0-9]{4}$"),
        "CA", Pattern.compile("^[A-Za-z][0-9][A-Za-z] ?[0-9][A-Za-z][0-9]$"),
        "GB", Pattern.compile("^[A-Za-z]{1,2}[0-9][A-Za-z0-9]? ?[0-9][A-Za-z]{2}$"));

    /** The UAE has no postcodes; asking for one makes customers invent "00000". */
    private static final Set<String> NO_POSTCODE = Set.of("AE");

    /** Carriers cannot route a parcel in these without the state, province or emirate. */
    private static final Set<String> REGION_REQUIRED = Set.of("US", "CA", "AU", "AE");

    private AddressRules() {}

    /** Normalises an ISO country code, defaulting to India for clients that predate it. */
    public static String countryOf(String shipCountry) {
        return shipCountry == null || shipCountry.isBlank()
            ? INDIA : shipCountry.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Refuses an address that cannot be in {@code country}.
     *
     * <p>400 rather than 422: these are malformed input, the same class of error
     * the request's own bean validation reports.
     */
    public static void validate(String country, String phone, String postalCode,
                         String shipStateCode, String region) {
        if (INDIA.equals(country)) {
            require(phone != null && IN_PHONE.matcher(phone).matches(), "order.address.phone",
                "phone must be a 10-digit Indian mobile number");
            require(postalCode != null && IN_PIN.matcher(postalCode).matches(),
                "order.address.postal_code", "postalCode must be a valid 6-digit PIN code");
            require(shipStateCode != null && IN_STATE.matcher(shipStateCode).matches(),
                "order.address.state", "shipStateCode must be a 2-digit GST state code");
            return;
        }
        require(shipStateCode == null || shipStateCode.isBlank(), "order.address.state",
            "shipStateCode is a GST state code and applies only to Indian addresses");
        require(phone != null && INTL_PHONE.matcher(phone.trim()).matches(),
            "order.address.phone", "phone must be an international number, e.g. +33 1 23 45 67 89");

        boolean blankPostcode = postalCode == null || postalCode.isBlank();
        if (NO_POSTCODE.contains(country)) {
            require(blankPostcode || ANY_POSTCODE.matcher(postalCode.trim()).matches(),
                "order.address.postal_code", "postalCode is not valid for %s".formatted(country));
        } else {
            Pattern shape = POSTCODES.getOrDefault(country, ANY_POSTCODE);
            require(!blankPostcode && shape.matcher(postalCode.trim()).matches(),
                "order.address.postal_code", "postalCode is not a valid %s postcode".formatted(country));
        }
        if (REGION_REQUIRED.contains(country)) {
            require(region != null && !region.isBlank(), "order.address.region",
                "region (state or province) is required for %s".formatted(country));
        }
        require(region == null || region.length() <= 80, "order.address.region",
            "region must be at most 80 characters");
    }

    private static void require(boolean ok, String code, String message) {
        if (!ok) throw BusinessException.badRequest(code, message);
    }
}
