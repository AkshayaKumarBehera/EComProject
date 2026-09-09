package com.fashion.commerce.occ;

import java.util.*;

/**
 * The states and union territories of India, by ISO 3166-2:IN code.
 *
 * <p>OOTB clients populate a region from a dropdown and send back the isocode,
 * not the name — {@code {"region": {"isocode": "IN-WB"}}}. Without a lookup that
 * arrives as an address with no state at all, which matters well beyond the
 * label on an envelope: place of supply is what decides CGST+SGST against IGST,
 * so a missing or misspelt state is a tax question, not a cosmetic one.
 *
 * <p>The table therefore runs both ways, and normalises a name that came in as
 * free text ("west bengal", "Orissa") to its canonical spelling.
 */
public final class IndianRegions {

    /** Canonical ISO 3166-2:IN code to canonical name. */
    private static final Map<String, String> BY_CODE = new LinkedHashMap<>();

    /** Canonical and historical names, lowercased, to canonical code. */
    private static final Map<String, String> BY_NAME = new HashMap<>();

    /**
     * Codes in circulation that ISO does not use. Several states were renamed or
     * created after the vendor lists that most catalogues were seeded from, so
     * both spellings are in the wild; rejecting the older one would break real
     * clients for no benefit.
     */
    private static final Map<String, String> ALIASES = Map.of(
        "OD", "OR",   // Odisha
        "CG", "CT",   // Chhattisgarh
        "UK", "UT",   // Uttarakhand
        "TS", "TG",   // Telangana
        "DN", "DH",   // Dadra and Nagar Haveli, before the 2020 merger
        "DD", "DH");  // Daman and Diu, likewise

    private static void state(String code, String name, String... formerNames) {
        BY_CODE.put(code, name);
        BY_NAME.put(name.toLowerCase(Locale.ROOT), code);
        for (String former : formerNames) {
            BY_NAME.put(former.toLowerCase(Locale.ROOT), code);
        }
    }

    static {
        state("AN", "Andaman and Nicobar Islands");
        state("AP", "Andhra Pradesh");
        state("AR", "Arunachal Pradesh");
        state("AS", "Assam");
        state("BR", "Bihar");
        state("CH", "Chandigarh");
        state("CT", "Chhattisgarh", "Chattisgarh");
        state("DH", "Dadra and Nagar Haveli and Daman and Diu",
              "Dadra and Nagar Haveli", "Daman and Diu");
        state("DL", "Delhi", "NCT of Delhi", "New Delhi");
        state("GA", "Goa");
        state("GJ", "Gujarat");
        state("HR", "Haryana");
        state("HP", "Himachal Pradesh");
        state("JK", "Jammu and Kashmir");
        state("JH", "Jharkhand");
        state("KA", "Karnataka");
        state("KL", "Kerala");
        state("LA", "Ladakh");
        state("LD", "Lakshadweep");
        state("MP", "Madhya Pradesh");
        state("MH", "Maharashtra");
        state("MN", "Manipur");
        state("ML", "Meghalaya");
        state("MZ", "Mizoram");
        state("NL", "Nagaland");
        state("OR", "Odisha", "Orissa");
        state("PY", "Puducherry", "Pondicherry");
        state("PB", "Punjab");
        state("RJ", "Rajasthan");
        state("SK", "Sikkim");
        state("TN", "Tamil Nadu");
        state("TG", "Telangana");
        state("TR", "Tripura");
        state("UP", "Uttar Pradesh");
        state("UT", "Uttarakhand", "Uttaranchal");
        state("WB", "West Bengal");
    }

    private IndianRegions() {
    }

    /**
     * The canonical state name for an isocode, accepting {@code IN-WB} or plain
     * {@code WB}, in any case, and the non-ISO spellings above.
     */
    public static Optional<String> nameFor(String isocode) {
        return Optional.ofNullable(BY_CODE.get(canonicalCode(isocode)));
    }

    /** The full {@code IN-WB} form for a state name, canonical or historical. */
    public static Optional<String> isocodeFor(String name) {
        if (name == null) return Optional.empty();
        return Optional.ofNullable(BY_NAME.get(name.trim().toLowerCase(Locale.ROOT)))
            .map(code -> "IN-" + code);
    }

    /**
     * The canonical spelling of a state name, or the name unchanged when it is
     * not one we know. Unrecognised names are kept rather than rejected: this is
     * an address book, and refusing to save something a customer typed because a
     * lookup table is incomplete is worse than storing it as given.
     */
    public static String normalise(String name) {
        if (name == null) return null;
        String code = BY_NAME.get(name.trim().toLowerCase(Locale.ROOT));
        return code == null ? name.trim() : BY_CODE.get(code);
    }

    /** Every state and union territory, canonical code to canonical name. */
    public static java.util.Map<String, String> all() {
        return java.util.Collections.unmodifiableMap(BY_CODE);
    }

    /** Whether an isocode names a real Indian state or union territory. */
    public static boolean isKnownCode(String isocode) {
        return BY_CODE.containsKey(canonicalCode(isocode));
    }

    private static String canonicalCode(String isocode) {
        if (isocode == null) return "";
        String code = isocode.trim().toUpperCase(Locale.ROOT);
        if (code.startsWith("IN-")) code = code.substring(3);
        return ALIASES.getOrDefault(code, code);
    }
}
