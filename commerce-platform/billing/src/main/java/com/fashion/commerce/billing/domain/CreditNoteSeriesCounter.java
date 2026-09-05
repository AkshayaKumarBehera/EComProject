package com.fashion.commerce.billing.domain;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The credit-note serial for one registration in one financial year.
 *
 * <p>A counter row rather than a PostgreSQL sequence, for the same reason
 * invoices use one: a sequence does not roll back, so a refund that failed
 * halfway would burn a number and leave a hole in a statutory series. A hole is
 * something an assessing officer asks about, and "the transaction failed" is not
 * evidence anyone can produce a year later.
 */
@Entity
@Table(name = "credit_note_series_counter")
@IdClass(CreditNoteSeriesCounter.Key.class)
public class CreditNoteSeriesCounter {

    @Id @Column(name = "gst_registration_id", nullable = false) private UUID gstRegistrationId;
    @Id @Column(name = "financial_year", nullable = false, length = 9) private String financialYear;

    @Column(name = "last_number", nullable = false) private long lastNumber;
    @Column(name = "updated_at",  nullable = false) private Instant updatedAt;

    protected CreditNoteSeriesCounter() {}

    public UUID getGstRegistrationId() { return gstRegistrationId; }
    public String getFinancialYear()   { return financialYear; }
    public long getLastNumber()        { return lastNumber; }

    public static class Key implements Serializable {
        private UUID gstRegistrationId;
        private String financialYear;

        public Key() {}

        public Key(UUID gstRegistrationId, String financialYear) {
            this.gstRegistrationId = gstRegistrationId;
            this.financialYear = financialYear;
        }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(gstRegistrationId, k.gstRegistrationId)
                && Objects.equals(financialYear, k.financialYear);
        }

        @Override public int hashCode() { return Objects.hash(gstRegistrationId, financialYear); }
    }
}
