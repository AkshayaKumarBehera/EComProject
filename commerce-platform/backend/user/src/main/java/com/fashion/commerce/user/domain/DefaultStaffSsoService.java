package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.api.AuthTokens;
import com.fashion.commerce.user.api.OidcFailure;
import com.fashion.commerce.user.api.OidcProvider;
import com.fashion.commerce.user.api.StaffAudit;
import com.fashion.commerce.user.api.StaffSsoService;
import com.fashion.commerce.user.persistence.StaffUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Staff sign-in through an external OpenID Connect provider.
 *
 * <p>What this class decides, and why each rule exists:
 *
 * <ul>
 *   <li><b>It never creates an operator.</b> The provider vouches for who someone
 *       is, not for whether they may run the catalogue. An unknown email is
 *       refused; an administrator sets operators up, with their roles.</li>
 *   <li><b>An identity is matched by subject, not email.</b> The first sign-in
 *       binds the provider's subject to the operator (matching a verified email
 *       that once); after that the subject decides. An email can be changed or
 *       recycled at the provider; a subject cannot.</li>
 *   <li><b>An unverified email is not an identity.</b> Otherwise anyone able to
 *       claim an address at the provider could claim an operator's account.</li>
 *   <li><b>The attempt belongs to one browser.</b> A cookie set at the start is
 *       checked at the callback, so someone cannot feed a victim's browser a
 *       callback for a sign-in the victim never began.</li>
 *   <li><b>Everything is single-use and short-lived:</b> the state, the callback
 *       and the ticket each work once.</li>
 *   <li><b>No token ever goes in a URL.</b> The browser gets a one-time ticket in
 *       the fragment and trades it for a session over a POST.</li>
 * </ul>
 *
 * <p>Password sign-in is untouched and stays the fallback: nothing here is on
 * its path, and a provider that is down affects only this class.
 */
@Service
class DefaultStaffSsoService implements StaffSsoService {

    private static final Logger log = LoggerFactory.getLogger(DefaultStaffSsoService.class);

    /** Long enough to sign in at the provider (a password, an MFA prompt), short enough to be disposable. */
    private static final Duration ATTEMPT_TTL = Duration.ofMinutes(10);
    /** From the callback to the Backoffice's exchange: one redirect and one request. */
    private static final Duration TICKET_TTL = Duration.ofSeconds(60);

    private final Map<String, OidcProvider> providers;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final StaffUserRepository staff;
    private final StaffSessionIssuer sessions;
    private final StaffAudit audit;
    private final RefreshTokenService refreshTokens;
    private final String publicBaseUrl;
    private final String backofficeUrl;
    private final SecureRandom random = new SecureRandom();

    DefaultStaffSsoService(ObjectProvider<OidcProvider> providers, JdbcTemplate jdbc,
                           PlatformTransactionManager transactions, StaffUserRepository staff,
                           StaffSessionIssuer sessions, StaffAudit audit,
                           RefreshTokenService refreshTokens,
                           @Value("${commerce.identity.public-base-url:}") String publicBaseUrl,
                           @Value("${commerce.identity.backoffice-url:}") String backofficeUrl) {
        this.providers = providers.orderedStream()
            .collect(Collectors.toUnmodifiableMap(OidcProvider::code, Function.identity()));
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactions);
        this.staff = staff;
        this.sessions = sessions;
        this.audit = audit;
        this.refreshTokens = refreshTokens;
        this.publicBaseUrl = trimSlash(publicBaseUrl);
        this.backofficeUrl = backofficeUrl == null || backofficeUrl.isBlank()
            ? this.publicBaseUrl + "/backoffice" : trimSlash(backofficeUrl);
        if (!this.providers.isEmpty()) requireUsableBaseUrl(this.publicBaseUrl);
    }

    /**
     * The redirect URI the provider sends people back to is built from this, not
     * from the request's Host header, which a caller controls. Over plain http it
     * would also carry the authorization code in the clear — acceptable only
     * where it cannot leave the machine.
     */
    private static void requireUsableBaseUrl(String base) {
        URI uri;
        try {
            uri = URI.create(base);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("commerce.identity.public-base-url is not a URL: " + base);
        }
        String host = uri.getHost() == null ? "" : uri.getHost();
        boolean loopback = host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]");
        if (!"https".equals(uri.getScheme()) && !(loopback && "http".equals(uri.getScheme()))) {
            throw new IllegalStateException("commerce.identity.public-base-url must be https "
                + "(http is allowed only for localhost); single sign-on is switched on and "
                + "the sign-in redirects back to this address: " + base);
        }
    }

    // ------------------------------------------------------------------ query

    @Override
    public List<ProviderInfo> providers() {
        return providers.values().stream()
            .map(p -> new ProviderInfo(p.code(), p.displayName()))
            .sorted(java.util.Comparator.comparing(ProviderInfo::code)).toList();
    }

    // ------------------------------------------------------------------ begin

    @Override
    public Started begin(String providerCode) {
        OidcProvider provider = require(providerCode);

        String state = token();
        String nonce = token();
        String verifier = token();           // 43 characters: within RFC 7636's 43–128
        String binding = token();
        String challenge = base64Url(sha256(verifier.getBytes(StandardCharsets.US_ASCII)));

        jdbc.update("""
            INSERT INTO sso_login (provider, state_hash, binding_hash, nonce, code_verifier, expires_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """, provider.code(), hash(state), hash(binding), nonce, verifier,
            Timestamp.from(Instant.now().plus(ATTEMPT_TTL)));

        try {
            return Started.to(provider.authorizationUri(redirectUri(provider.code()), state, nonce,
                challenge), binding);
        } catch (OidcFailure unreachable) {
            log.warn("Single sign-on provider {} could not be asked to start a sign-in: {}",
                provider.code(), unreachable.getMessage());
            return Started.failed(Error.PROVIDER_UNAVAILABLE);
        }
    }

    // --------------------------------------------------------------- complete

    private record Attempt(UUID id, String bindingHash, String nonce, String verifier) {}

    @Override
    public Completed complete(String providerCode, String code, String state, String browserBinding,
                              String providerError) {
        OidcProvider provider = providers.get(providerCode == null ? "" : providerCode.toLowerCase(Locale.ROOT));
        if (provider == null || state == null || state.isBlank()) {
            return Completed.failed(Error.SESSION_EXPIRED);
        }

        Optional<Attempt> found = jdbc.query("""
            SELECT id, binding_hash, nonce, code_verifier FROM sso_login
             WHERE state_hash = ? AND provider = ? AND status = 'STARTED' AND expires_at > now()
            """, (rs, n) -> new Attempt(rs.getObject("id", UUID.class), rs.getString("binding_hash"),
                rs.getString("nonce"), rs.getString("code_verifier")),
            hash(state), provider.code()).stream().findFirst();
        if (found.isEmpty()) return Completed.failed(Error.SESSION_EXPIRED);
        Attempt attempt = found.get();

        // Checked before the attempt is claimed, so a callback from some other
        // browser cannot use up the real person's sign-in.
        if (browserBinding == null || !MessageDigest.isEqual(
                hash(browserBinding).getBytes(StandardCharsets.US_ASCII),
                attempt.bindingHash().getBytes(StandardCharsets.US_ASCII))) {
            return Completed.failed(Error.SESSION_EXPIRED);
        }

        // One claim: a replayed callback finds nothing to claim.
        if (jdbc.update("UPDATE sso_login SET status = 'EXCHANGING' WHERE id = ? AND status = 'STARTED'",
                attempt.id()) != 1) {
            return Completed.failed(Error.SESSION_EXPIRED);
        }

        if (providerError != null && !providerError.isBlank()) {
            return fail(attempt, Error.PROVIDER_DENIED, provider, "provider reported " + providerError);
        }
        if (code == null || code.isBlank()) {
            return fail(attempt, Error.SESSION_EXPIRED, provider, "no authorization code");
        }

        OidcProvider.Identity identity;
        try {
            identity = provider.exchange(code, redirectUri(provider.code()), attempt.verifier(),
                attempt.nonce());
        } catch (OidcFailure failure) {
            return fail(attempt, failure.kind() == OidcFailure.Kind.UNAVAILABLE
                ? Error.PROVIDER_UNAVAILABLE : Error.PROVIDER_DENIED, provider, failure.getMessage());
        }

        if (!identity.emailVerified() || identity.email() == null || identity.email().isBlank()) {
            return fail(attempt, Error.EMAIL_NOT_VERIFIED, provider, "email not verified");
        }

        try {
            Completed outcome = tx.execute(status -> authenticate(attempt, provider, identity));
            return outcome == null ? fail(attempt, Error.SESSION_EXPIRED, provider, "no outcome") : outcome;
        } catch (DataIntegrityViolationException raced) {
            // Two first sign-ins for the same operator at once: one wins the binding.
            return fail(attempt, Error.IDENTITY_MISMATCH, provider, "binding raced");
        }
    }

    /** Finds the operator, binds the identity if this is the first time, and issues the ticket. */
    private Completed authenticate(Attempt attempt, OidcProvider provider, OidcProvider.Identity identity) {
        Optional<UUID> bound = jdbc.query(
            "SELECT staff_user_id FROM staff_identity WHERE provider = ? AND subject = ?",
            (rs, n) -> rs.getObject(1, UUID.class), provider.code(), identity.subject())
            .stream().findFirst();

        StaffUser user;
        if (bound.isPresent()) {
            user = staff.findById(bound.get()).orElse(null);
        } else {
            user = staff.findByEmailIgnoreCase(identity.email().trim()).orElse(null);
            if (user != null) {
                Integer already = jdbc.queryForObject(
                    "SELECT count(*) FROM staff_identity WHERE staff_user_id = ? AND provider = ?",
                    Integer.class, user.getId(), provider.code());
                if (already != null && already > 0) {
                    return failedWithin(attempt, Error.IDENTITY_MISMATCH, provider, "operator already linked");
                }
                jdbc.update("""
                    INSERT INTO staff_identity (provider, subject, staff_user_id, email_at_link)
                    VALUES (?, ?, ?, ?)
                    """, provider.code(), identity.subject(), user.getId(), identity.email().trim());
            }
        }

        // One answer for "no such operator" and "suspended": the person has proved
        // who they are to the provider, but the Backoffice owes them no more.
        if (user == null || !user.isActive()) {
            return failedWithin(attempt, Error.NOT_PROVISIONED, provider, "no active operator");
        }

        jdbc.update("UPDATE staff_identity SET last_login_at = now() WHERE provider = ? AND subject = ?",
            provider.code(), identity.subject());
        user.recordLogin(Instant.now());

        String ticket = token();
        jdbc.update("""
            UPDATE sso_login SET status = 'AUTHENTICATED', staff_user_id = ?, ticket_hash = ?,
                                 expires_at = ? WHERE id = ?
            """, user.getId(), hash(ticket), Timestamp.from(Instant.now().plus(TICKET_TTL)), attempt.id());
        audit.recordAs(user.getId(), user.getEmail(), "STAFF_SSO_LOGIN", "STAFF",
            user.getId().toString(), Map.of("provider", provider.code()));
        return Completed.ticket(ticket);
    }

    private Completed fail(Attempt attempt, Error error, OidcProvider provider, String reason) {
        jdbc.update("UPDATE sso_login SET status = 'FAILED' WHERE id = ?", attempt.id());
        // The reason names what happened, never the code, a token or the address.
        log.warn("Single sign-on via {} refused: {} ({})", provider.code(), error, reason);
        return Completed.failed(error);
    }

    /** {@link #fail} from inside the transaction, where the status change must still stick. */
    private Completed failedWithin(Attempt attempt, Error error, OidcProvider provider, String reason) {
        return fail(attempt, error, provider, reason);
    }

    // --------------------------------------------------------------- exchange

    @Override
    @Transactional
    public AuthTokens exchange(String ticket) {
        if (ticket == null || ticket.isBlank() || ticket.length() > 128) throw invalidTicket();

        // Claimed and read in one statement: of two simultaneous requests with the
        // same ticket, exactly one gets a row back.
        Optional<UUID> operator = jdbc.query("""
            UPDATE sso_login SET status = 'COMPLETED'
             WHERE ticket_hash = ? AND status = 'AUTHENTICATED' AND expires_at > now()
            RETURNING staff_user_id
            """, (rs, n) -> rs.getObject(1, UUID.class), hash(ticket)).stream().findFirst();

        StaffUser user = operator.flatMap(staff::findById).orElseThrow(DefaultStaffSsoService::invalidTicket);
        if (!user.isActive()) throw invalidTicket();
        return sessions.issue(user);
    }

    private static BusinessException invalidTicket() {
        return BusinessException.unauthorized("sso.ticket_invalid", "Sign-in failed");
    }

    // ------------------------------------------------------------------ admin

    @Override
    @Transactional(readOnly = true)
    public List<Link> linksFor(UUID staffUserId) {
        return jdbc.query("""
            SELECT provider, email_at_link, linked_at, last_login_at FROM staff_identity
             WHERE staff_user_id = ? ORDER BY provider
            """, (rs, n) -> new Link(rs.getString("provider"), rs.getString("email_at_link"),
                rs.getTimestamp("linked_at").toInstant(),
                rs.getTimestamp("last_login_at") == null ? null : rs.getTimestamp("last_login_at").toInstant()),
            staffUserId);
    }

    @Override
    @Transactional
    public void unlink(UUID staffUserId, String providerCode) {
        int removed = jdbc.update("DELETE FROM staff_identity WHERE staff_user_id = ? AND provider = ?",
            staffUserId, providerCode == null ? "" : providerCode.toLowerCase(Locale.ROOT));
        if (removed == 0) throw BusinessException.notFound("SSO link", providerCode);
        // The binding is what vouched for those sessions' owner; end them with it.
        refreshTokens.revokeAllForStaff(staffUserId, "ADMIN");
        audit.record("STAFF_SSO_UNLINKED", "STAFF", staffUserId.toString(),
            Map.of("provider", providerCode));
    }

    // ---------------------------------------------------------------- landing

    @Override
    public URI landing(Completed result) {
        return result.ticket() != null
            ? URI.create(backofficeUrl + "/sso/complete#ticket=" + result.ticket())
            : landing(result.error());
    }

    @Override
    public URI landing(Error error) {
        return URI.create(backofficeUrl + "/sso/complete#error=" + error.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean useSecureCookie() {
        return publicBaseUrl.startsWith("https://");
    }

    // ----------------------------------------------------------------- upkeep

    /** The attempts are disposable; an hour past expiry nothing can want them. */
    @Scheduled(fixedDelayString = "${commerce.identity.purge-interval:3600000}",
               initialDelayString = "${commerce.identity.purge-initial-delay:300000}")
    void purge() {
        try {
            jdbc.update("DELETE FROM sso_login WHERE expires_at < now() - interval '1 hour'");
        } catch (RuntimeException e) {
            log.warn("Single sign-on purge failed: {}", e.getClass().getSimpleName());
        }
    }

    // ----------------------------------------------------------------- detail

    private OidcProvider require(String providerCode) {
        OidcProvider provider = providers.get(providerCode == null ? "" : providerCode.toLowerCase(Locale.ROOT));
        if (provider == null) throw BusinessException.notFound("SSO provider", providerCode);
        return provider;
    }

    private String redirectUri(String providerCode) {
        return publicBaseUrl + "/staff/auth/sso/" + providerCode + "/callback";
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    /** 32 random bytes, URL-safe: 43 characters. */
    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return base64Url(bytes);
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);   // every JVM has SHA-256
        }
    }

    private static String hash(String value) {
        return HexFormat.of().formatHex(sha256(value.getBytes(StandardCharsets.UTF_8)));
    }
}
