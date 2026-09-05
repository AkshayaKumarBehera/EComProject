package com.fashion.commerce.it;

import com.fashion.commerce.billing.api.FinancialYear;
import com.fashion.commerce.billing.api.InvoiceNumberService;
import com.fashion.commerce.billing.domain.GstRegistration;
import com.fashion.commerce.billing.domain.LegalEntity;
import com.fashion.commerce.billing.persistence.GstRegistrationRepository;
import com.fashion.commerce.billing.persistence.LegalEntityRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-2 parity: "GST invoice numbers are sequential, gap-free and per registration".
 *
 * <p>This matters as much as the inventory reservation test and fails in the same
 * quiet way. A duplicated or skipped invoice number is invisible in the
 * application and surfaces at filing time, months later, when it is expensive.
 */
class InvoiceNumberingIT extends AbstractIntegrationTest {

    @Autowired InvoiceNumberService invoices;
    @Autowired LegalEntityRepository entities;
    @Autowired GstRegistrationRepository registrations;
    @Autowired TransactionTemplate tx;

    UUID westBengal, odisha;

    @BeforeEach
    void registrations() {
        LegalEntity brand = tx.execute(s ->
            entities.save(new LegalEntity("BRAND-A", "Brand A Retail Pvt Ltd").pan("AAACI1195H")));

        westBengal = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(brand.getId()).orElseThrow(),
            "19", "West Bengal", "19AAACI1195H1ZS", "WB")).getId());
        odisha = tx.execute(s -> registrations.save(new GstRegistration(
            entities.findById(brand.getId()).orElseThrow(),
            "21", "Odisha", "21AAACI1195H1ZT", "OD")).getId());
    }

    private String allocate(UUID registration, LocalDate on) {
        return tx.execute(s -> invoices.allocate(registration, on));
    }

    @Test
    @DisplayName("numbers are sequential from one within a registration and year")
    void sequential_from_one() {
        LocalDate day = LocalDate.of(2026, 8, 20);
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000001");
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000002");
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000003");
    }

    @Test
    @DisplayName("each registration keeps its own independent series")
    void series_are_per_registration() {
        LocalDate day = LocalDate.of(2026, 8, 20);
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000001");
        assertThat(allocate(odisha, day))
            .as("Odisha must start at 1, not continue West Bengal's series")
            .isEqualTo("OD/2026-27/000001");
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000002");
    }

    @Test
    @DisplayName("the series restarts in the new financial year")
    void series_restarts_each_financial_year() {
        assertThat(allocate(westBengal, LocalDate.of(2026, 3, 31)))
            .as("31 March still belongs to 2025-26")
            .isEqualTo("WB/2025-26/000001");
        assertThat(allocate(westBengal, LocalDate.of(2026, 4, 1)))
            .as("1 April starts 2026-27 and restarts numbering")
            .isEqualTo("WB/2026-27/000001");
    }

    @Test
    @DisplayName("the Indian financial year boundary is 1 April, not 1 January")
    void financial_year_boundary() {
        assertThat(FinancialYear.of(LocalDate.of(2026, 4, 1))).isEqualTo("2026-27");
        assertThat(FinancialYear.of(LocalDate.of(2026, 3, 31))).isEqualTo("2025-26");
        assertThat(FinancialYear.of(LocalDate.of(2026, 12, 31))).isEqualTo("2026-27");
        assertThat(FinancialYear.of(LocalDate.of(2027, 1, 1))).isEqualTo("2026-27");
        assertThat(FinancialYear.of(LocalDate.of(2099, 5, 1)))
            .as("two-digit end year must wrap, not print 100")
            .isEqualTo("2099-00");
    }

    @Test
    @DisplayName("a rolled-back transaction returns its number instead of burning it")
    void rollback_does_not_burn_a_number() {
        LocalDate day = LocalDate.of(2026, 8, 20);
        assertThat(allocate(westBengal, day)).isEqualTo("WB/2026-27/000001");

        // This is precisely why a counter row is used instead of a SEQUENCE:
        // a sequence would consume 000002 permanently and leave a gap.
        assertThatThrownBy(() -> tx.execute(s -> {
            invoices.allocate(westBengal, day);
            throw new IllegalStateException("payment failed after numbering");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(allocate(westBengal, day))
            .as("the abandoned number must be reissued — a GST series cannot have gaps")
            .isEqualTo("WB/2026-27/000002");
    }

    @Test
    @DisplayName("20 concurrent allocations produce 20 distinct, gap-free numbers")
    void concurrent_allocation_is_gap_free() throws Exception {
        int threads = 20;
        LocalDate day = LocalDate.of(2026, 8, 20);
        var pool = Executors.newFixedThreadPool(threads);
        var startLine = new CountDownLatch(1);
        var done = new CountDownLatch(threads);
        var issued = Collections.synchronizedList(new ArrayList<String>());

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    startLine.await();
                    issued.add(allocate(westBengal, day));
                } catch (Exception ignored) {
                    // a failed allocation shows up as a missing number below
                } finally {
                    done.countDown();
                }
            });
        }
        startLine.countDown();
        assertThat(done.await(60, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();

        assertThat(issued).hasSize(threads);
        assertThat(new HashSet<>(issued))
            .as("no invoice number may ever be issued twice")
            .hasSize(threads);

        List<Integer> sequence = issued.stream()
            .map(s -> Integer.valueOf(s.substring(s.lastIndexOf('/') + 1)))
            .sorted().toList();
        assertThat(sequence)
            .as("the series must be 1..20 with no gaps")
            .isEqualTo(java.util.stream.IntStream.rangeClosed(1, threads).boxed().toList());
    }
}
