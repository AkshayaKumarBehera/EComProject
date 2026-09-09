package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.persistence.OAuthClientRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Registers the first OAuth2 client, once.
 *
 * <p>Same reasoning as the staff bootstrap: the OCC surface requires a token,
 * obtaining one requires a registered client, and a fresh database has none — so
 * without this the compatibility surface can never be opened. Credentials come
 * from the environment because a secret in a migration is a secret in the
 * repository.
 */
@Component
class OAuthClientBootstrap {

    private static final Logger log = LoggerFactory.getLogger(OAuthClientBootstrap.class);

    private final OAuthClientRepository clients;
    private final PasswordEncoder passwords;
    private final String clientId;
    private final String secret;

    OAuthClientBootstrap(OAuthClientRepository clients, PasswordEncoder passwords,
                         @Value("${commerce.occ.bootstrap-client-id:}") String clientId,
                         @Value("${commerce.occ.bootstrap-client-secret:}") String secret) {
        this.clients = clients;
        this.passwords = passwords;
        this.clientId = clientId;
        this.secret = secret;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void registerFirstClient() {
        if (clientId.isBlank() || secret.isBlank()) return;
        if (clients.findByClientId(clientId).isPresent()) return;

        clients.save(new OAuthClient(clientId, passwords.encode(secret),
            "Bootstrap OCC client",
            // Both grants, because a storefront browses anonymously and then
            // signs a shopper in through the same client.
            Set.of("client_credentials", "password", "refresh_token"),
            Set.of("basic")));

        // The id, never the secret — this line lands in a log aggregator.
        log.info("Registered OCC OAuth2 client {}", clientId);
    }
}
