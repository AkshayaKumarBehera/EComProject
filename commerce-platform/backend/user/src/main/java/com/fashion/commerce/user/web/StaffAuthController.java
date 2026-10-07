package com.fashion.commerce.user.web;

import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Back-office sign-in and operator administration.
 *
 * <p>Under {@code /staff} rather than {@code /auth} so the two principals never
 * share a route. A single login endpoint that decided which kind of account you
 * were by looking you up in two tables is how a shopper ends up holding a token
 * that authorization treats as an operator.
 */
@RestController
@RequestMapping("/staff")
class StaffAuthController {

    private final StaffAuthenticationService staff;
    private final StaffSsoService sso;

    StaffAuthController(StaffAuthenticationService staff, StaffSsoService sso) {
        this.staff = staff;
        this.sso = sso;
    }

    record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    record RefreshRequest(@NotBlank String refreshToken) {}
    record CreateRequest(@NotBlank @Email String email, @NotBlank String password,
                         @NotBlank String firstName, String lastName,
                         @NotEmpty Set<String> roles) {}
    record RolesRequest(@NotEmpty Set<String> roles) {}

    @PostMapping("/auth/login")
    AuthTokens login(@Valid @RequestBody LoginRequest request) {
        return staff.login(request.email(), request.password());
    }

    @PostMapping("/auth/refresh")
    AuthTokens refresh(@Valid @RequestBody RefreshRequest request) {
        return staff.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    void logout(@Valid @RequestBody RefreshRequest request) {
        staff.logout(request.refreshToken());
    }

    /** Who am I — the console reads its own permissions from here. */
    @GetMapping("/me")
    StaffProfile me() {
        return staff.profile(CurrentStaff.require().id());
    }

    @GetMapping("/operators")
    List<StaffProfile> operators() {
        return staff.listAll();
    }

    @PostMapping("/operators")
    StaffProfile create(@Valid @RequestBody CreateRequest request) {
        return staff.create(request.email(), request.password(),
            request.firstName(), request.lastName(), request.roles());
    }

    @PutMapping("/operators/{id}/roles")
    void setRoles(@PathVariable UUID id, @Valid @RequestBody RolesRequest request) {
        staff.setRoles(id, request.roles());
    }

    @PostMapping("/operators/{id}/suspend")
    void suspend(@PathVariable UUID id) {
        staff.suspend(id);
    }

    /** The identity-provider accounts an operator is bound to. Under {@code /operators}, so ADMIN only. */
    @GetMapping("/operators/{id}/sso")
    List<StaffSsoService.Link> ssoLinks(@PathVariable UUID id) {
        return sso.linksFor(id);
    }

    /**
     * Unbinds an operator from a provider, so a different identity can be linked at
     * their next sign-in — the recovery for an operator whose provider account
     * changed. They can still sign in with their password meanwhile.
     */
    @DeleteMapping("/operators/{id}/sso/{provider}")
    void unlinkSso(@PathVariable UUID id, @PathVariable String provider) {
        sso.unlink(id, provider);
    }
}
