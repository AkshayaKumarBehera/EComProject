package com.fashion.commerce.billing.domain;

import com.fashion.commerce.billing.api.*;
import com.fashion.commerce.billing.persistence.CreditNoteRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Service
class DefaultCreditNoteService implements CreditNoteService {

    private final CreditNoteRepository notes;
    private final InvoiceNumberService numbers;

    DefaultCreditNoteService(CreditNoteRepository notes, InvoiceNumberService numbers) {
        this.notes = notes;
        this.numbers = numbers;
    }

    @Override
    @Transactional
    public CreditNoteView issue(CreditNoteCommand command) {
        // One note per return. A second would reverse the same tax twice, and
        // the serial it burned could not be explained.
        notes.findByReturnRequestId(command.returnRequestId()).ifPresent(existing -> {
            throw BusinessException.conflict("credit_note.exists",
                "A credit note already exists for this return: " + existing.getNoteNumber());
        });

        String number = numbers.allocateCreditNote(command.gstRegistrationId(), LocalDate.now());

        return view(notes.save(new CreditNote(
            command.returnRequestId(), command.consignmentId(), command.gstRegistrationId(),
            number, command.againstInvoice(), command.placeOfSupplyState(),
            command.taxTreatment(), command.taxableValue(), command.taxAmount())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CreditNoteView> forReturn(UUID returnRequestId) {
        return notes.findByReturnRequestId(returnRequestId).map(this::view);
    }

    private CreditNoteView view(CreditNote note) {
        return new CreditNoteView(note.getId(), note.getNoteNumber(), note.getAgainstInvoice(),
            note.getTaxTreatment(), note.getTaxableValue(), note.getCgstAmount(),
            note.getSgstAmount(), note.getIgstAmount(), note.getTotalAmount(), note.getIssuedAt());
    }
}
