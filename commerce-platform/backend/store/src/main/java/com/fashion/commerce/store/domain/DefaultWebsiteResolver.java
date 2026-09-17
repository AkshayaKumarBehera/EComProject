package com.fashion.commerce.store.domain;

import com.fashion.commerce.store.api.WebsiteResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultWebsiteResolver implements WebsiteResolver {

    private final JdbcTemplate jdbc;

    DefaultWebsiteResolver(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebsiteRef> resolveByHost(String host) {
        String normalised = normalise(host);
        if (normalised == null) return Optional.empty();

        // website_domain first: it is the table that models several domains per
        // website, which is what a migration between hostnames needs. website.domain
        // is the primary one and is matched too, so a website configured before
        // website_domain existed still resolves.
        return jdbc.query("""
            SELECT w.id, w.store_id, w.code, w.domain
              FROM website w
              LEFT JOIN website_domain wd ON wd.website_id = w.id
             WHERE w.status = 'ACTIVE'
               AND (lower(wd.domain) = ? OR lower(w.domain) = ?)
             ORDER BY (lower(w.domain) = ?) DESC
             LIMIT 1
            """,
            (rs, n) -> new WebsiteRef(rs.getObject("id", UUID.class),
                rs.getObject("store_id", UUID.class), rs.getString("code"), rs.getString("domain")),
            normalised, normalised, normalised).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WebsiteRef> resolveByPathPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) return Optional.empty();
        // Resolves through the store's url_path: the path-prefix mechanism was
        // built for stores, and a website inherits its store's segment rather
        // than owning a competing one of its own.
        return jdbc.query("""
            SELECT w.id, w.store_id, w.code, w.domain
              FROM store s
              JOIN website w ON w.store_id = s.id AND w.status = 'ACTIVE'
             WHERE lower(s.url_path) = ? AND s.active
             ORDER BY w.created_at
             LIMIT 1
            """,
            (rs, n) -> new WebsiteRef(rs.getObject("id", UUID.class),
                rs.getObject("store_id", UUID.class), rs.getString("code"), rs.getString("domain")),
            prefix.trim().toLowerCase(Locale.ROOT)).stream().findFirst();
    }

    /**
     * Lower-cases and strips the port. Hostnames are case-insensitive, and
     * {@code shop.example.com:8443} is the same website as
     * {@code shop.example.com} — a dev port must not make a site unreachable.
     *
     * <p>Rejects anything with a slash or whitespace rather than trying to clean
     * it: a Host header carrying a path is not a hostname, and the safe answer to
     * a malformed one is no website at all.
     */
    private static String normalise(String host) {
        if (host == null || host.isBlank()) return null;
        String trimmed = host.trim().toLowerCase(Locale.ROOT);
        if (trimmed.chars().anyMatch(c -> c == '/' || c == '\\' || Character.isWhitespace(c))) {
            return null;
        }
        int port = trimmed.lastIndexOf(':');
        // lastIndexOf, and only when what follows is numeric: an IPv6 literal is
        // full of colons and none of them is a port.
        if (port > 0 && trimmed.substring(port + 1).chars().allMatch(Character::isDigit)) {
            trimmed = trimmed.substring(0, port);
        }
        return trimmed.isBlank() ? null : trimmed;
    }
}
