package com.fashion.commerce.billing.persistence;

import com.fashion.commerce.billing.domain.InvoiceSeriesCounter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface InvoiceSeriesCounterRepository
        extends JpaRepository<InvoiceSeriesCounter, InvoiceSeriesCounter.Key> {

    /**
     * Atomically claims the next number, creating the year's counter on first use.
     *
     * <p>One statement rather than read-then-write: an upsert with {@code ON
     * CONFLICT ... DO UPDATE} takes the row lock and increments inside the same
     * statement, so two concurrent orders cannot both read the same value. The
     * lock is held to the end of the caller's transaction, which is what makes
     * the number recoverable on rollback.
     */
    @Query(value = """
        INSERT INTO invoice_series_counter (gst_registration_id, financial_year, last_number)
        VALUES (CAST(:registrationId AS uuid), :financialYear, 1)
        ON CONFLICT (gst_registration_id, financial_year)
        DO UPDATE SET last_number = invoice_series_counter.last_number + 1,
                      updated_at  = now()
        RETURNING last_number
        """, nativeQuery = true)
    long claimNext(@Param("registrationId") UUID registrationId,
                   @Param("financialYear") String financialYear);
}
