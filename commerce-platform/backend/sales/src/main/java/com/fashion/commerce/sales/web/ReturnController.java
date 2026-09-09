package com.fashion.commerce.sales.web;

import com.fashion.commerce.sales.api.ReturnCommands;
import com.fashion.commerce.sales.api.ReturnService;
import com.fashion.commerce.sales.api.ReturnView;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * What a customer can do with a return.
 *
 * <p>Under {@code /account} so the filter chain requires a session: a return
 * moves money, and a guest order's lookup token is a weaker credential than a
 * login. Guests can still see the order; sending it back is a signed-in action.
 */
@RestController
@RequestMapping("/account/returns")
class ReturnController {

    private final ReturnService returns;

    ReturnController(ReturnService returns) { this.returns = returns; }

    record LineRequest(@NotNull UUID orderEntryId, @Positive int quantity) {}

    record RaiseRequest(@NotBlank String orderNumber,
                        @NotEmpty List<LineRequest> lines,
                        @NotBlank String reason,
                        String comment,
                        @NotBlank String refundDestination) {}

    @PostMapping
    ReturnView raise(@Valid @RequestBody RaiseRequest request) {
        UUID customerId = CurrentCustomer.require();
        return returns.request(new ReturnCommands.Request(
            request.orderNumber(),
            request.lines().stream()
                .map(l -> new ReturnCommands.Line(l.orderEntryId(), l.quantity())).toList(),
            request.reason(), request.comment(), request.refundDestination()), customerId);
    }

    @GetMapping
    List<ReturnView> mine() {
        return returns.forCustomer(CurrentCustomer.require());
    }

    @GetMapping("/{code}")
    ReturnView one(@PathVariable String code) {
        ReturnView found = returns.byCode(code);
        // Ownership is re-checked here because a return code is short enough to
        // guess, and "signed in" is not the same as "this is yours".
        returns.forCustomer(CurrentCustomer.require()).stream()
            .filter(r -> r.code().equals(code)).findFirst()
            .orElseThrow(() -> com.fashion.commerce.shared.error.BusinessException
                .notFound("Return", code));
        return found;
    }

    @PostMapping("/{code}/cancel")
    ReturnView cancel(@PathVariable String code) {
        return returns.cancel(code, CurrentCustomer.require());
    }
}
