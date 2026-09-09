package com.fashion.commerce.billing.persistence;

import com.fashion.commerce.billing.domain.CreditNoteSeriesCounter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/**
 * The credit-note serial, claimed one at a time.
 *
 * <p>A counter row rather than a PostgreSQL sequence, for the same reason
 * invoices use one: a sequence does not roll back, so a failed refund would burn
 * a number and leave a hole in a statutory series. A hole is something an
 * assessing officer asks about, and "the transaction failed" is not an answer
 * anyone can evidence a year later.
 *
 * <p>{@code ON CONFLICT ... DO UPDATE ... RETURNING} claims the next value and
 * creates the year's row in one statement, taking a row lock that serialises
 * concurrent refunds for the same registration.
 */
public interface CreditNoteSeriesCounterRepository
        extends JpaRepository<CreditNoteSeriesCounter, CreditNoteSeriesCounter.Key> {

    @Query(value = """
        INSERT INTO credit_note_series_counter (gst_registration_id, financial_year, last_number)
        VALUES (CAST(:registrationId AS uuid), :financialYear, 1)
        ON CONFLICT (gst_registration_id, financial_year)
        DO UPDATE SET last_number = credit_note_series_counter.last_number + 1,
                      updated_at = now()
        RETURNING last_number
        """, nativeQuery = true)
    long claimNext(@Param("registrationId") UUID registrationId,
                   @Param("financialYear") String financialYear);
}
