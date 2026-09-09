package com.fashion.commerce.user.domain;

import com.fashion.commerce.shared.error.BusinessException;
import com.fashion.commerce.user.api.CustomerAdminService;
import com.fashion.commerce.user.persistence.CustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
class DefaultCustomerAdminService implements CustomerAdminService {

    private final CustomerRepository customers;

    DefaultCustomerAdminService(CustomerRepository customers) { this.customers = customers; }

    @Override
    @Transactional(readOnly = true)
    public CustomerAdminPage listAll(int page, int size, String q) {
        var pageable = PageRequest.of(page, Math.min(size, 100));
        Page<Customer> result = (q == null || q.isBlank())
            ? customers.findAllRegistered(pageable)
            : customers.search(q.trim(), pageable);
        var items = result.getContent().stream().map(this::toSummary).toList();
        return new CustomerAdminPage(items, result.getTotalElements(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerSummary> find(java.util.UUID customerId) {
        return customers.findById(customerId).map(this::toSummary);
    }

    @Override
    @Transactional
    public void disable(java.util.UUID customerId) {
        require(customerId).disable();
    }

    @Override
    @Transactional
    public void enable(java.util.UUID customerId) {
        require(customerId).enable();
    }

    private Customer require(java.util.UUID customerId) {
        return customers.findById(customerId)
            .orElseThrow(() -> BusinessException.notFound("Customer", customerId));
    }

    private CustomerSummary toSummary(Customer c) {
        return new CustomerSummary(c.getId(), c.getEmail(), c.getPhone(), c.getFirstName(),
            c.getLastName(), c.getStatus(), c.getLastLoginAt());
    }
}
