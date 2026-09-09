package com.fashion.commerce.admin;

import com.fashion.commerce.sales.api.OrderQueryService;
import com.fashion.commerce.sales.api.OrderQueryService.OrderSummary;
import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.api.AccountService;
import com.fashion.commerce.user.api.AddressView;
import com.fashion.commerce.user.api.CustomerAdminService;
import com.fashion.commerce.user.api.CustomerAdminService.CustomerSummary;
import com.fashion.commerce.user.api.CustomerProfile;
import com.fashion.commerce.user.api.StaffAudit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Customer writes, audited — the same reason {@link MerchandisingService}
 * exists. Also composes the detail view: profile, addresses and group
 * membership already exist on {@code AccountService} (scoped to one
 * customer by construction, so reusable here as-is), and order history on
 * {@code OrderQueryService}; nothing needed duplicating, only assembling.
 */
@Service
public class CustomerOperationsService {

    private final CustomerAdminService customers;
    private final AccountService accounts;
    private final OrderQueryService orders;
    private final StaffAudit audit;

    CustomerOperationsService(CustomerAdminService customers, AccountService accounts,
                              OrderQueryService orders, StaffAudit audit) {
        this.customers = customers;
        this.accounts = accounts;
        this.orders = orders;
        this.audit = audit;
    }

    public record CustomerDetail(CustomerSummary summary, CustomerProfile profile,
                                 List<AddressView> addresses, List<AccountService.CustomerGroup> groups,
                                 List<OrderSummary> orders) {}

    @Transactional(readOnly = true)
    public CustomerDetail detail(UUID customerId) {
        CustomerSummary summary = customers.find(customerId)
            .orElseThrow(() -> BusinessException.notFound("Customer", customerId));
        return new CustomerDetail(summary, accounts.profile(customerId), accounts.addresses(customerId),
            accounts.groups(customerId), orders.historyFor(customerId));
    }

    @Transactional
    public void disable(UUID customerId) {
        customers.disable(customerId);
        audit.record("CUSTOMER_DISABLED", "CUSTOMER", customerId.toString(), Map.of());
    }

    @Transactional
    public void enable(UUID customerId) {
        customers.enable(customerId);
        audit.record("CUSTOMER_ENABLED", "CUSTOMER", customerId.toString(), Map.of());
    }

    /** PII-scrub, not a delete — see {@code Customer.close}'s own note. ADMIN-only; see {@code SecurityConfig}. */
    @Transactional
    public void close(UUID customerId) {
        accounts.closeAccount(customerId);
        audit.record("CUSTOMER_CLOSED", "CUSTOMER", customerId.toString(), Map.of());
    }
}
