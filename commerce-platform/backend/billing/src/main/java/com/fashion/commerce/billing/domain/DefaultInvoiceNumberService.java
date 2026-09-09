package com.fashion.commerce.billing.domain;

import com.fashion.commerce.billing.api.FinancialYear;
import com.fashion.commerce.billing.api.InvoiceNumberService;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.CreditNoteSeriesCounterRepository;
import com.fashion.commerce.billing.persistence.InvoiceSeriesCounterRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
class DefaultInvoiceNumberService implements InvoiceNumberService {

    private final GstRegistrationRepository registrations;
    private final InvoiceSeriesCounterRepository counters;
    private final CreditNoteSeriesCounterRepository creditNoteCounters;

    DefaultInvoiceNumberService(GstRegistrationRepository registrations,
                                InvoiceSeriesCounterRepository counters,
                                CreditNoteSeriesCounterRepository creditNoteCounters) {
        this.registrations = registrations;
        this.counters = counters;
        this.creditNoteCounters = creditNoteCounters;
    }

    @Override
    @Transactional   // REQUIRED, not REQUIRES_NEW: the number must roll back with the order
    public String allocate(UUID gstRegistrationId, LocalDate issueDate) {
        GstRegistration registration = registrations.findById(gstRegistrationId)
            .orElseThrow(() -> BusinessException.notFound("GstRegistration", gstRegistrationId));

        String financialYear = FinancialYear.of(issueDate);
        long next = counters.claimNext(gstRegistrationId, financialYear);

        return "%s/%s/%06d".formatted(
            registration.getInvoiceSeriesPrefix(), financialYear, next);
    }

    @Override
    @Transactional   // REQUIRED: the number must roll back with the refund
    public String allocateCreditNote(UUID gstRegistrationId, LocalDate issueDate) {
        GstRegistration registration = registrations.findById(gstRegistrationId)
            .orElseThrow(() -> BusinessException.notFound("GstRegistration", gstRegistrationId));

        String financialYear = FinancialYear.of(issueDate);
        long next = creditNoteCounters.claimNext(gstRegistrationId, financialYear);

        return "%s/%s/%06d".formatted(
            registration.getCreditNoteSeriesPrefix(), financialYear, next);
    }
}
