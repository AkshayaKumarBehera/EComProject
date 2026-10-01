package com.fashion.commerce.store.domain;

import com.fashion.commerce.store.api.MarketResolver;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultMarketResolver implements MarketResolver {

    private final CommerceConfigurationSnapshots snapshots;

    DefaultMarketResolver(CommerceConfigurationSnapshots snapshots) { this.snapshots = snapshots; }

    /**
     * Matching happens in memory, over the one cached list.
     *
     * <p>Not only for the query count. The candidates include a market code sent
     * by the client, and a per-code query would put that string in a cache key —
     * letting anyone churn the cache with codes that match nothing. The list of a
     * website's live markets is small, complete and keyed by nothing the caller
     * controls, so every lookup can be answered from it.
     */
    @Override
    public Optional<MarketRef> resolve(UUID websiteId, MarketCandidates candidates) {
        if (websiteId == null) return Optional.empty();
        MarketCandidates supplied = candidates == null ? MarketCandidates.NONE : candidates;
        List<MarketRef> live = snapshots.liveMarkets(websiteId);

        // Each candidate is matched *within this website*, so a market code
        // belonging to a different website cannot be reached by naming it. That
        // is the whole validation: it is not enough for the market to exist.
        for (String candidate : supplied.inPrecedenceOrder()) {
            Optional<MarketRef> match = live.stream()
                .filter(market -> market.marketCode().equalsIgnoreCase(candidate.trim())
                    || market.urlPrefix().equalsIgnoreCase(candidate.trim()))
                .findFirst();
            if (match.isPresent()) return match;
        }
        // Only a market actually flagged default. Taking the first of the list
        // would invent a default for a website that has not chosen one, which is
        // a silent decision about where a shopper's money goes.
        return live.stream().filter(MarketRef::isDefault).findFirst();
    }

    @Override
    public List<MarketRef> availableMarkets(UUID websiteId) {
        return websiteId == null ? List.of() : snapshots.liveMarkets(websiteId);
    }
}
