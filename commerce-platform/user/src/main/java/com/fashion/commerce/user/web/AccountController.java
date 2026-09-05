package com.fashion.commerce.user.web;

import com.fashion.commerce.user.api.*;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * The signed-in customer's own data.
 *
 * <p>Every method derives the customer from the bearer token via
 * {@link CurrentCustomer}. No endpoint here accepts a customer id, because an
 * id in a path or body is a request rather than a claim — and honouring it is
 * exactly how one account reads another's addresses.
 */
@RestController
@RequestMapping("/account")
class AccountController {

    private final AccountService account;
    private final PasswordService passwords;
    private final AuthenticationService auth;

    AccountController(AccountService account, PasswordService passwords,
                      AuthenticationService auth) {
        this.account = account;
        this.passwords = passwords;
        this.auth = auth;
    }

    record UpdateProfile(@Size(max = 80) String firstName,
                         @Size(max = 80) String lastName,
                         @jakarta.validation.constraints.Email String email,
                         String preferredLocale) {}

    record ChangePassword(String currentPassword,
                          @NotBlank @Size(min = 8, max = 128) String newPassword) {}

    @GetMapping("/profile")
    CustomerProfile profile() {
        return account.profile(CurrentCustomer.require());
    }

    @PutMapping("/profile")
    CustomerProfile updateProfile(@Valid @RequestBody UpdateProfile request) {
        return account.updateProfile(CurrentCustomer.require(), request.firstName(),
            request.lastName(), request.email(), request.preferredLocale());
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody ChangePassword request) {
        passwords.changePassword(CurrentCustomer.require(),
            request.currentPassword(), request.newPassword());
    }

    @PostMapping("/logout-everywhere")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logoutEverywhere() {
        auth.logoutEverywhere(CurrentCustomer.require());
    }

    @GetMapping("/addresses")
    List<AddressView> addresses() {
        return account.addresses(CurrentCustomer.require());
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    AddressView addAddress(@RequestBody AddressCommand command) {
        return account.addAddress(CurrentCustomer.require(), command);
    }

    @PutMapping("/addresses/{addressId}")
    AddressView updateAddress(@PathVariable UUID addressId, @RequestBody AddressCommand command) {
        return account.updateAddress(CurrentCustomer.require(), addressId, command);
    }

    @DeleteMapping("/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAddress(@PathVariable UUID addressId) {
        account.deleteAddress(CurrentCustomer.require(), addressId);
    }

    @PutMapping("/addresses/{addressId}/default-shipping")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setDefaultShipping(@PathVariable UUID addressId) {
        account.setDefaultShipping(CurrentCustomer.require(), addressId);
    }

    @PutMapping("/addresses/{addressId}/default-billing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setDefaultBilling(@PathVariable UUID addressId) {
        account.setDefaultBilling(CurrentCustomer.require(), addressId);
    }
}
