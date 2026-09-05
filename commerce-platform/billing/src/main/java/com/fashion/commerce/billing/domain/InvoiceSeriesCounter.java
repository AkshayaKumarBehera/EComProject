package com.fashion.commerce.billing.domain;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The last invoice number issued for one registration in one financial year.
 *
 * <p>A counter row rather than a PostgreSQL sequence, deliberately. Sequences are
 * non-transactional: a rolled-back order would consume a number permanently, and
 * a GST invoice series with unexplained gaps is a problem at assessment time.
 * A row participates in the caller's transaction, so a rollback returns the
 * number — at the cost of serialising allocation per registration, which is
 * exactly the guarantee wanted.
 */
@Entity
@Table(name = "invoice_series_counter")
@IdClass(InvoiceSeriesCounter.Key.class)
public class InvoiceSeriesCounter {

    @Id @Column(name = "gst_registration_id", nullable = false) private UUID gstRegistrationId;
    @Id @Column(name = "financial_year", nullable = false, length = 9) private String financialYear;

    @Column(name = "last_number", nullable = false) private long lastNumber;
    @Column(name = "updated_at",  nullable = false) private Instant updatedAt;

    protected InvoiceSeriesCounter() {}

    public UUID getGstRegistrationId() { return gstRegistrationId; }
    public String getFinancialYear()   { return financialYear; }
    public long getLastNumber()        { return lastNumber; }

    public static class Key implements Serializable {
        private UUID gstRegistrationId;
        private String financialYear;

        public Key() {}
        public Key(UUID gstRegistrationId, String financialYear) {
            this.gstRegistrationId = gstRegistrationId; this.financialYear = financialYear;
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
