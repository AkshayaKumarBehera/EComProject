package com.fashion.commerce.store.api;

import java.util.List;
import java.util.UUID;

/**
 * Whether a WebsiteMarket is configured well enough to go live, and what is
 * missing if not.
 *
 * <h2>A report, never a gate on configuration</h2>
 *
 * This answers a question about a market; it does not stop anyone editing one.
 * §35 warns about circular activation dependencies, and the shape that creates
 * them is a readiness check that refuses writes: assigning a currency would
 * require the market to be ready, which requires a currency. So readiness is
 * computed on demand, activation consults it, and nothing else does.
 *
 * <p>For the same reason it reads through
 * {@link EffectiveCommerceConfigurationResolver#resolveForConfiguration} — a
 * draft market has to be inspectable before it can be activated.
 */
public interface WebsiteMarketReadinessService {

    /** How much a failed check matters. */
    enum Severity {
        /** Cannot go live with this unresolved. */
        BLOCKER,
        /** Can go live, but somebody should look. */
        WARNING
    }

    /**
     * @param check   a stable code, so a UI can order and translate these rather
     *                than displaying whatever sentence the backend chose
     * @param detail  what specifically is wrong, in the operator's terms
     */
    record ReadinessIssue(String check, Severity severity, String detail) {}

    /**
     * @param ready true when no BLOCKER remains. Warnings do not prevent
     *              activation — a market with no promotions configured is odd,
     *              not broken, and refusing to launch it would be this service
     *              overruling a merchandiser about their own campaign calendar.
     */
    record ReadinessReport(UUID websiteMarketId, String marketCode, boolean ready,
                           List<ReadinessIssue> issues) {

        public List<ReadinessIssue> blockers() {
            return issues.stream().filter(i -> i.severity() == Severity.BLOCKER).toList();
        }
    }

    /**
     * Evaluates every check against the current configuration.
     *
     * @throws com.fashion.commerce.shared.error.BusinessException 404 if the
     *         WebsiteMarket does not exist
     */
    ReadinessReport evaluate(UUID websiteMarketId);
}
