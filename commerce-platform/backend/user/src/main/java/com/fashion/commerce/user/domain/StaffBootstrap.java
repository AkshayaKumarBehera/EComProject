package com.fashion.commerce.user.domain;

import com.fashion.commerce.user.api.StaffAuthenticationService;
import com.fashion.commerce.user.api.StaffRoles;
import com.fashion.commerce.user.persistence.StaffUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Creates the first administrator, once.
 *
 * <p>Creating an operator requires ADMIN, and a fresh database has none — so
 * without this the console can never be opened. The credentials come from the
 * environment rather than a migration because a password committed to a
 * repository is a password everyone has, and because a seeded default that
 * nobody rotates is the single most reliable way into a system.
 *
 * <p>Runs only when {@code staff_user} is empty. It will not resurrect a
 * deliberately suspended administrator, and it will not silently reset a
 * password if the variables are left set in a running environment.
 */
@Component
class StaffBootstrap {

    private static final Logger log = LoggerFactory.getLogger(StaffBootstrap.class);

    private final StaffUserRepository staff;
    private final StaffAuthenticationService authentication;
    private final String email;
    private final String password;

    StaffBootstrap(StaffUserRepository staff, StaffAuthenticationService authentication,
                   @Value("${commerce.staff.bootstrap-email:}") String email,
                   @Value("${commerce.staff.bootstrap-password:}") String password) {
        this.staff = staff;
        this.authentication = authentication;
        this.email = email;
        this.password = password;
    }

    @EventListener(ApplicationReadyEvent.class)
    void createFirstAdministrator() {
        if (staff.count() > 0) return;

        if (email.isBlank() || password.isBlank()) {
            // Warned rather than failed: a storefront with no back-office user
            // still serves customers, and refusing to start would take the shop
            // down over a console nobody is trying to open yet.
            log.warn("No staff accounts exist and no bootstrap credentials are configured. "
                   + "Set commerce.staff.bootstrap-email and commerce.staff.bootstrap-password "
                   + "to create the first administrator.");
            return;
        }

        authentication.create(email, password, "Initial", "Administrator",
            Set.of(StaffRoles.ADMIN));
        // The address, never the password — this line lands in a log aggregator.
        log.info("Created the initial administrator {}. Change this password and remove the "
               + "bootstrap variables.", email);
    }
}
