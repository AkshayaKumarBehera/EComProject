package com.fashion.commerce.occ.web;

import com.fashion.commerce.occ.IndianRegions;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.api.AddressCommand;
import com.fashion.commerce.user.api.AddressView;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Between OOTB's {@code AddressWsDTO} and this platform's address model.
 *
 * <p>Shared by the address book and the cart, which is the whole point: the two
 * surfaces describe the same address, and two copies of this mapping would drift
 * into two subtly different addresses for one customer — a name split one way
 * here and another way there is the kind of difference nobody notices until an
 * invoice disagrees with a shipping label.
 */
@Component
public class OccAddressMapper {

    /** The one country this platform ships to; the store agrees, and is checked. */
    public static final String COUNTRY = "IN";

    // --------------------------------------------------------------- outbound

    public OccDtos.Address view(AddressView a) {
        String[] parts = splitName(a.recipientName());
        String isocode = IndianRegions.isocodeFor(a.state()).orElse(null);

        return new OccDtos.Address(a.id().toString(), null, null,
            parts[0], parts[1], a.label(),
            a.line1(), a.line2(), a.city(),
            a.state() == null ? null
                // isocode is what a client matches its region dropdown against,
                // so an address that round-trips through an edit form keeps its
                // state selected instead of coming back blank.
                : new OccDtos.Region(isocode,
                    isocode == null ? null : isocode.substring(3),
                    a.country(), a.state()),
            a.landmark(), a.postalCode(), a.phone(), a.phone(), null,
            a.country() == null ? null : new OccDtos.Country(a.country(),
                new Locale("", a.country()).getDisplayCountry()),
            Boolean.TRUE, a.defaultShipping(), Boolean.TRUE,
            formatted(a));
    }

    /**
     * One line, as a client prints it on a confirmation screen.
     *
     * <p>Composed here so every caller shows the same thing; five callers
     * assembling it themselves is five slightly different addresses.
     */
    public String formatted(AddressView a) {
        return Stream.of(a.recipientName(), a.line1(), a.line2(), a.landmark(),
                a.city(), a.state(), a.postalCode())
            .filter(Objects::nonNull).filter(p -> !p.isBlank())
            .collect(Collectors.joining(", "));
    }

    // ---------------------------------------------------------------- inbound

    /**
     * Builds the command, optionally on top of an existing address.
     *
     * @param base when non-null, absent fields keep their current value — the
     *             difference between PATCH and PUT
     */
    public AddressCommand command(OccDtos.Address in, AddressView base) {
        try {
            return new AddressCommand(
                coalesce(in.companyName(), base == null ? null : base.label()),
                coalesce(name(in), base == null ? null : base.recipientName()),
                coalesce(phone(in), base == null ? null : base.phone()),
                coalesce(in.line1(), base == null ? null : base.line1()),
                coalesce(in.line2(), base == null ? null : base.line2()),
                // OOTB has no landmark; district is the only slot for extra
                // locality detail, and mapping it keeps a client's round trip
                // from silently discarding what the customer typed.
                coalesce(in.district(), base == null ? null : base.landmark()),
                coalesce(in.town(), base == null ? null : base.city()),
                region(in, base),
                coalesce(in.postalCode(), base == null ? null : base.postalCode()));
        } catch (IllegalArgumentException e) {
            // AddressCommand validates in its constructor; surfaced as a 400 so a
            // client sees a bad request rather than a server fault.
            throw BusinessException.badRequest("address.invalid", e.getMessage());
        }
    }

    /**
     * The state, from whichever of the two forms the client sent.
     *
     * <p>A name wins over an isocode when both are present — it is what the
     * customer actually saw on screen. An isocode alone is resolved through the
     * lookup, because a Spartacus region dropdown sends nothing else, and an
     * address saved with no state at all would go on to be taxed as though the
     * place of supply were unknown.
     */
    public String region(OccDtos.Address in, AddressView base) {
        OccDtos.Region region = in.region();
        if (region != null && region.name() != null && !region.name().isBlank()) {
            return IndianRegions.normalise(region.name());
        }
        if (region != null && region.isocode() != null && !region.isocode().isBlank()) {
            return IndianRegions.nameFor(region.isocode())
                // Silently dropping an unknown code would save an address that
                // is missing the one field GST is computed from.
                .orElseThrow(() -> BusinessException.badRequest("address.region_unknown",
                    "Not an Indian state or union territory: " + region.isocode()));
        }
        return base == null ? null : base.state();
    }

    /**
     * Splits on the first space only.
     *
     * <p>Indian names do not divide reliably into two parts, so everything after
     * the first space stays together — which makes the round trip through a
     * client lossless, however many words the customer entered.
     */
    public static String[] splitName(String full) {
        if (full == null || full.isBlank()) return new String[]{null, null};
        int space = full.trim().indexOf(' ');
        return space < 0 ? new String[]{full.trim(), null}
            : new String[]{full.substring(0, space).trim(), full.substring(space + 1).trim()};
    }

    public static String name(OccDtos.Address a) {
        String joined = Stream.of(a.firstName(), a.lastName())
            .filter(Objects::nonNull).filter(p -> !p.isBlank())
            .collect(Collectors.joining(" "));
        return joined.isBlank() ? null : joined;
    }

    /** Either field is accepted; OOTB clients populate one or the other. */
    public static String phone(OccDtos.Address a) {
        return coalesce(a.phone(), a.cellphone());
    }

    public static String coalesce(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred : fallback;
    }
}
