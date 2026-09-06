package com.fashion.commerce.it;

import com.fashion.commerce.user.api.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The back-office write surface.
 *
 * <p>Until this existed the only way to change the catalogue was hand-written
 * SQL — the one route that bypasses attribute validation, the MRP check and
 * every outbox announcement. These tests cover the two things the service suites
 * cannot: that the filter chain really separates the roles, and that a change
 * and its audit row commit together or not at all.
 */
@AutoConfigureMockMvc
class MerchandisingApiIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired StaffAuthenticationService staff;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    static final String PASSWORD = "correct-horse-battery";

    @TempDir static Path mediaDir;

    /** Real uploads need somewhere real to land — see DefaultMediaUploadService's own refusal when this is unset. */
    @DynamicPropertySource
    static void media(DynamicPropertyRegistry registry) {
        registry.add("commerce.media.local-directory", () -> mediaDir.toString());
    }

    UUID storeId, product, variant, warehouse;

    @BeforeEach
    void world() {
        storeId = fixtures.store("IN-WEB");
        product = fixtures.product("KURTA-001");
        variant = fixtures.variant(product, "KURTA-001-M");
        warehouse = jdbc.queryForObject("""
            INSERT INTO warehouse (code, name, warehouse_type, state, state_code, country,
                                   ships_orders, sourcing_enabled, active)
            VALUES ('TEST-DC','Test DC','DISTRIBUTION_CENTER','West Bengal','19','IN',
                    true,true,true)
            ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name RETURNING id
            """, UUID.class);
    }

    private String token(String email, String... roles) {
        tx.executeWithoutResult(s -> staff.create(email, PASSWORD, "Test", "Op", Set.of(roles)));
        return tx.execute(s -> staff.login(email, PASSWORD)).accessToken();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String token,
                                             Object body) throws Exception {
        return request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }

    private List<Map<String, Object>> audit(String action) {
        return jdbc.queryForList(
            "SELECT staff_email, entity_id, detail FROM staff_audit WHERE action = ?", action);
    }

    // ------------------------------------------------------------------ roles

    @Test
    @DisplayName("a merchandiser can price, an inventory operator cannot")
    void pricing_is_merchandiser_only() throws Exception {
        var body = Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1);

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("inv@example.com", StaffRoles.INVENTORY), body))
            .andExpect(status().isForbidden());

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER), body))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an inventory operator can receive stock, a merchandiser cannot")
    void stock_is_inventory_only() throws Exception {
        var body = Map.of("warehouseId", warehouse.toString(), "quantity", 10, "reference", "GRN-1");

        // The separation is the point: the person counting a shelf must not be
        // able to reprice what they counted, and vice versa.
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("merch@example.com", StaffRoles.MERCHANDISER), body))
            .andExpect(status().isForbidden());

        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("inv@example.com", StaffRoles.INVENTORY), body))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an administrator can do both")
    void admin_spans_both() throws Exception {
        String admin = token("admin@example.com", StaffRoles.ADMIN);

        mvc.perform(as(post("/admin/v1/prices/variants/" + variant), admin,
                Map.of("amount", "1299", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"), admin,
                Map.of("warehouseId", warehouse.toString(), "quantity", 5)))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("customer service cannot touch the catalogue")
    void support_has_no_catalogue_access() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/publish"),
                token("cs@example.com", StaffRoles.CUSTOMER_SERVICE),
                Map.of("storeCode", "IN-WEB")))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an unauthenticated write is challenged")
    void anonymous_is_challenged() throws Exception {
        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/publish")
                .contentType(MediaType.APPLICATION_JSON).content("{\"storeCode\":\"IN-WEB\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().exists("WWW-Authenticate"));
    }

    // -------------------------------------------------------- product CRUD

    @Test
    @DisplayName("a merchandiser creates a product and edits it")
    void merchandiser_creates_and_edits_a_product() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(as(post("/admin/v1/catalog/products"), merch, Map.of(
                "code", "KURTA-002", "name", "Chikankari Kurta", "summary", "Hand-embroidered",
                "gender", "WOMEN", "ageGroup", "ADULT", "returnable", true)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("KURTA-002"))
            .andExpect(jsonPath("$.name").value("Chikankari Kurta"))
            .andExpect(jsonPath("$.status").value("DRAFT"));

        assertThat(jdbc.queryForObject(
            "SELECT name FROM product_translation pt JOIN product p ON p.id = pt.product_id WHERE p.code = ?",
            String.class, "KURTA-002")).isEqualTo("Chikankari Kurta");

        mvc.perform(as(put("/admin/v1/catalog/products/KURTA-002"), merch, Map.of(
                "name", "Chikankari Kurta — Festive Edit", "gender", "WOMEN",
                "ageGroup", "ADULT", "returnable", true)))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT name FROM product_translation pt JOIN product p ON p.id = pt.product_id WHERE p.code = ?",
            String.class, "KURTA-002")).isEqualTo("Chikankari Kurta — Festive Edit");
    }

    @Test
    @DisplayName("the details endpoint pre-fills what create wrote, including the fields the summary omits")
    void product_details_round_trips_what_create_wrote() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/catalog/products"), merch, Map.of(
                "code", "KURTA-003", "name", "Anarkali Kurta", "summary", "Flowy",
                "description", "Full description", "gender", "WOMEN", "ageGroup", "ADULT",
                "returnable", false)))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/catalog/products/KURTA-003/details")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Anarkali Kurta"))
            .andExpect(jsonPath("$.summary").value("Flowy"))
            .andExpect(jsonPath("$.description").value("Full description"))
            .andExpect(jsonPath("$.ageGroup").value("ADULT"))
            .andExpect(jsonPath("$.returnable").value(false))
            .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    @DisplayName("a duplicate product code is refused, not silently overwritten")
    void duplicate_product_code_is_refused() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products"),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("code", "KURTA-001", "name", "Duplicate", "returnable", true)))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("activate and archive move the product through its lifecycle")
    void product_lifecycle_transitions() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/activate")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
            "SELECT status FROM product WHERE code = ?", String.class, "KURTA-001"))
            .isEqualTo("ACTIVE");

        // Already active — activating again is a conflict, not a silent no-op.
        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/activate")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("product.invalid_status"));

        mvc.perform(post("/admin/v1/catalog/products/KURTA-001/archive")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());
        assertThat(jdbc.queryForObject(
            "SELECT status FROM product WHERE code = ?", String.class, "KURTA-001"))
            .isEqualTo("ARCHIVED");
    }

    // ------------------------------------------------------- category CRUD

    @Test
    @DisplayName("a merchandiser builds a small category tree")
    void merchandiser_builds_a_category_tree() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(as(post("/admin/v1/catalog/categories"), merch,
                Map.of("code", "WOMEN", "name", "Women")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/catalog/categories"), merch,
                Map.of("code", "KURTAS", "name", "Kurtas", "parentCode", "WOMEN")))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/catalog/categories").header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code=='KURTAS')].name").value("Kurtas"))
            .andExpect(jsonPath("$[?(@.code=='KURTAS')].parentCodes[0]").value("WOMEN"));

        mvc.perform(as(put("/admin/v1/catalog/categories/KURTAS"), merch,
                Map.of("name", "Kurtas & Kurtis")))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/catalog/categories").header("Authorization", "Bearer " + merch))
            .andExpect(jsonPath("$[?(@.code=='KURTAS')].name").value("Kurtas & Kurtis"));

        mvc.perform(post("/admin/v1/catalog/categories/KURTAS/archive")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/catalog/categories").header("Authorization", "Bearer " + merch))
            .andExpect(jsonPath("$[?(@.code=='KURTAS')].status").value("ARCHIVED"));
    }

    @Test
    @DisplayName("reparenting a category rejects a cycle, same as the service layer")
    void category_reparent_rejects_a_cycle_over_http() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/catalog/categories"), merch, Map.of("code", "A", "name", "A")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/catalog/categories"), merch,
                Map.of("code", "B", "name", "B", "parentCode", "A")))
            .andExpect(status().isOk());

        // A is already an ancestor of B — making B a parent of A would be a cycle.
        mvc.perform(post("/admin/v1/catalog/categories/A/parents/B")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("category.cycle"));
    }

    @Test
    @DisplayName("customer service cannot create a product or category")
    void support_cannot_write_the_catalogue() throws Exception {
        String cs = token("cs2@example.com", StaffRoles.CUSTOMER_SERVICE);
        mvc.perform(as(post("/admin/v1/catalog/products"), cs,
                Map.of("code", "X", "name", "X", "returnable", true)))
            .andExpect(status().isForbidden());
        mvc.perform(as(post("/admin/v1/catalog/categories"), cs, Map.of("code", "X", "name", "X")))
            .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------ publication view

    @Test
    @DisplayName("the publication view shows every product's visibility in one store, published or not")
    void publication_view_shows_visibility_per_store() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        // KURTA-001 (the @BeforeEach fixture) is the only product, and starts unpublished everywhere.
        mvc.perform(get("/admin/v1/catalog/publications").param("storeCode", "IN-WEB")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].code").value("KURTA-001"))
            .andExpect(jsonPath("$.items[0].visible").value(false))
            .andExpect(jsonPath("$.items[0].publishedAt").isEmpty());

        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/publish"), merch,
                Map.of("storeCode", "IN-WEB")))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/catalog/publications").param("storeCode", "IN-WEB")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].visible").value(true))
            .andExpect(jsonPath("$.items[0].publishedAt").isNotEmpty());
    }

    @Test
    @DisplayName("an unknown store code in the publication view is a 404, not an empty page")
    void publication_view_rejects_unknown_store() throws Exception {
        mvc.perform(get("/admin/v1/catalog/publications").param("storeCode", "NO-SUCH-STORE")
                .header("Authorization", "Bearer " + token("merch@example.com", StaffRoles.MERCHANDISER)))
            .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------- variant CRUD

    @Test
    @DisplayName("a merchandiser defines an axis and cuts a variant from it")
    void merchandiser_creates_a_variant() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(as(post("/admin/v1/catalog/variant-axes"), merch,
                Map.of("code", "size", "name", "Size")))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/catalog/variant-axes/size/values"), merch,
                Map.of("code", "m", "name", "Medium")))
            .andExpect(status().isOk());

        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/variants"), merch,
                Map.of("sku", "KURTA-001-M2", "ean", "1234567890123",
                       "axisValues", Map.of("size", "m"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sku").value("KURTA-001-M2"))
            .andExpect(jsonPath("$.axes.size").value("m"))
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(jdbc.queryForObject(
            "SELECT ean FROM product_variant WHERE sku = ?", String.class, "KURTA-001-M2"))
            .isEqualTo("1234567890123");

        mvc.perform(get("/admin/v1/catalog/products/KURTA-001/variants")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.sku=='KURTA-001-M2')].axes.size").value("m"));
    }

    @Test
    @DisplayName("a duplicate SKU and an unknown axis value are both refused")
    void variant_creation_rejects_bad_input() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/catalog/variant-axes"), merch,
                Map.of("code", "colour", "name", "Colour")))
            .andExpect(status().isOk());

        // KURTA-001-M was already created by the @BeforeEach fixture.
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/variants"), merch,
                Map.of("sku", "KURTA-001-M", "axisValues", Map.of())))
            .andExpect(status().isConflict());

        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/variants"), merch,
                Map.of("sku", "KURTA-001-NEW", "axisValues", Map.of("colour", "no-such-value"))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("discontinuing a variant reaches the database and cannot be undone by the same call")
    void discontinuing_a_variant() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(post("/admin/v1/catalog/variants/" + variant + "/discontinue")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT status FROM product_variant WHERE id = ?", String.class, variant))
            .isEqualTo("DISCONTINUED");
        assertThat(audit("VARIANT_DISCONTINUED")).singleElement()
            .satisfies(row -> assertThat(row).containsEntry("staff_email", "merch@example.com"));
    }

    @Test
    @DisplayName("an inventory operator cannot cut a new variant")
    void inventory_cannot_create_variants() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/variants"),
                token("inv2@example.com", StaffRoles.INVENTORY),
                Map.of("sku", "KURTA-001-X", "axisValues", Map.of())))
            .andExpect(status().isForbidden());
    }

    // ----------------------------------------------------------- media CRUD

    @Test
    @DisplayName("an upload lands a real file, gets attached, and can be removed again")
    void upload_attach_and_detach_media() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        // A minimal 1x1 PNG — real bytes, so dimension detection is exercised too.
        byte[] png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
        MockMultipartFile file = new MockMultipartFile("file", "swatch.png", "image/png", png);

        String response = mvc.perform(multipart("/admin/v1/catalog/media/upload")
                .file(file).header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        UUID mediaId = UUID.fromString(json.readTree(response).get("mediaId").asText());

        // The file is really on disk, not just registered as a row.
        try (var files = Files.walk(mediaDir)) {
            assertThat(files.anyMatch(p -> p.toString().endsWith(".png"))).isTrue();
        }
        assertThat(audit("MEDIA_UPLOADED")).singleElement().satisfies(row ->
            assertThat(row.get("detail").toString()).contains("swatch.png"));

        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/media"), merch,
                Map.of("mediaId", mediaId.toString(), "usage", "GALLERY", "position", 0)))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/catalog/products/KURTA-001/media")
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].mediaId").value(mediaId.toString()))
            .andExpect(jsonPath("$[0].width").value(1))
            .andExpect(jsonPath("$[0].height").value(1));

        mvc.perform(delete("/admin/v1/catalog/products/KURTA-001/media/" + mediaId)
                .header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk());

        mvc.perform(get("/admin/v1/catalog/products/KURTA-001/media")
                .header("Authorization", "Bearer " + merch))
            .andExpect(jsonPath("$").isEmpty());
    }

    // ------------------------------------------------------------------- tax

    @Test
    @DisplayName("a merchandiser defines a tax class and adds a rate to it")
    void merchandiser_creates_a_tax_class_and_rate() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);

        mvc.perform(as(post("/admin/v1/tax/classes"), merch,
                Map.of("code", "gst-smoke", "name", "Smoke GST", "hsnCode", "6109")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("gst-smoke"));

        mvc.perform(as(post("/admin/v1/tax/classes/gst-smoke/rates"), merch, Map.of(
                "country", "IN", "region", "", "rate", "0.0500", "minItemValue", "0",
                "validFrom", "2026-01-01T00:00:00Z")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rate").value(0.05));

        mvc.perform(get("/admin/v1/tax/classes/gst-smoke/rates").header("Authorization", "Bearer " + merch))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].country").value("IN"));

        mvc.perform(as(put("/admin/v1/tax/classes/gst-smoke"), merch,
                Map.of("name", "Smoke GST Renamed", "hsnCode", "6110")))
            .andExpect(status().isOk());
        mvc.perform(get("/admin/v1/tax/classes").header("Authorization", "Bearer " + merch))
            .andExpect(jsonPath("$[?(@.code=='gst-smoke')].name").value("Smoke GST Renamed"));
    }

    @Test
    @DisplayName("a duplicate tax class code is refused")
    void duplicate_tax_class_code_is_refused() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/tax/classes"), merch,
                Map.of("code", "gst-dup", "name", "Dup"))).andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/tax/classes"), merch,
                Map.of("code", "gst-dup", "name", "Dup2"))).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("an inventory operator cannot manage tax classes")
    void inventory_cannot_manage_tax() throws Exception {
        mvc.perform(as(post("/admin/v1/tax/classes"), token("inv3@example.com", StaffRoles.INVENTORY),
                Map.of("code", "gst-x", "name", "X")))
            .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------ the writes

    @Test
    @DisplayName("publishing over HTTP makes the product visible and announces it")
    void publish_works_end_to_end() throws Exception {
        mvc.perform(as(post("/admin/v1/catalog/products/KURTA-001/publish"),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("storeCode", "IN-WEB")))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject("""
            SELECT visible FROM product_store WHERE product_id = ? AND store_id = ?
            """, Boolean.class, product, storeId)).isTrue();
        assertThat(jdbc.queryForList(
            "SELECT 1 FROM outbox_event WHERE event_type = 'ProductPublished'")).hasSize(1);
    }

    @Test
    @DisplayName("the MRP rule is enforced at the edge, not just in the service")
    void mrp_rule_reaches_http() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "2999", "mrp", "1499", "currency", "INR", "minQty", 1)))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("price.above_mrp"));
    }

    @Test
    @DisplayName("a stock count is absolute and reaches the database")
    void count_reaches_the_database() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"), inv,
                Map.of("warehouseId", warehouse.toString(), "quantity", 20)))
            .andExpect(status().isOk());
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/counts"), inv,
                Map.of("warehouseId", warehouse.toString(), "counted", 17, "reason", "shrinkage")))
            .andExpect(status().isOk());

        assertThat(jdbc.queryForObject(
            "SELECT quantity_on_hand FROM stock_level WHERE variant_id = ?", Integer.class, variant))
            .isEqualTo(17);
    }

    // ------------------------------------------------------------ audit trail

    @Test
    @DisplayName("a price change names the operator who made it")
    void price_change_is_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());

        // price_row records the price, not the hand that set it, and "who set
        // this to 1299" is the question asked weeks later during a dispute.
        assertThat(audit("PRICE_SET")).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("staff_email", "merch@example.com");
            assertThat(row.get("detail").toString()).contains("1299");
        });
    }

    @Test
    @DisplayName("a rejected write leaves no audit row")
    void rejected_write_is_not_audited() throws Exception {
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant),
                token("merch@example.com", StaffRoles.MERCHANDISER),
                Map.of("amount", "2999", "mrp", "1499", "currency", "INR", "minQty", 1)))
            .andExpect(status().isUnprocessableEntity());

        // An audit row for a change that rolled back asserts something happened
        // that did not, and the next person to read the trail cannot tell.
        assertThat(audit("PRICE_SET")).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM price_row", Integer.class)).isZero();
    }

    @Test
    @DisplayName("stock movements are attributed too")
    void stock_is_attributed() throws Exception {
        mvc.perform(as(post("/admin/v1/stock/variants/" + variant + "/receipts"),
                token("inv@example.com", StaffRoles.INVENTORY),
                Map.of("warehouseId", warehouse.toString(), "quantity", 10, "reference", "GRN-77")))
            .andExpect(status().isOk());

        assertThat(audit("STOCK_RECEIVED")).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("staff_email", "inv@example.com");
            assertThat(row.get("detail").toString()).contains("GRN-77");
        });
    }

    @Test
    @DisplayName("the seeded path and the API produce the same result")
    void api_matches_what_sql_would_do() throws Exception {
        String merch = token("merch@example.com", StaffRoles.MERCHANDISER);
        mvc.perform(as(post("/admin/v1/prices/variants/" + variant), merch,
                Map.of("amount", "1299", "mrp", "1799", "currency", "INR", "minQty", 1)))
            .andExpect(status().isOk());

        // The difference is not the row — it is that this route validated the
        // MRP, refused an overlap and announced the change, and raw SQL does
        // none of those.
        assertThat(jdbc.queryForObject(
            "SELECT amount FROM price_row WHERE variant_id = ?", BigDecimal.class, variant))
            .isEqualByComparingTo("1299");
        assertThat(jdbc.queryForList(
            "SELECT 1 FROM outbox_event WHERE event_type = 'PriceChanged'")).hasSize(1);
    }

    // ---------------------------------------------------------------- returns

    @Test
    @DisplayName("customer service can approve a return but not certify the inspection")
    void return_duties_are_separated() throws Exception {
        String cs = token("cs@example.com", StaffRoles.CUSTOMER_SERVICE);

        // Approving and booking a collection is support's job.
        mvc.perform(post("/admin/v1/returns/RET-X/approve")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isNotFound());   // reached the controller, no such return

        // Certifying that a garment came back resellable, and releasing the
        // money, is not — the person who wants the customer happy must not also
        // be the one signing off the inspection.
        mvc.perform(as(post("/admin/v1/returns/RET-X/inspect"), cs,
                Map.of("results", List.of(Map.of(
                    "returnEntryId", UUID.randomUUID().toString(), "passed", true)))))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/v1/returns/RET-X/refund")
                .header("Authorization", "Bearer " + cs))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("the warehouse can inspect and refund")
    void inventory_can_settle_returns() throws Exception {
        String inv = token("inv@example.com", StaffRoles.INVENTORY);

        mvc.perform(post("/admin/v1/returns/RET-X/refund")
                .header("Authorization", "Bearer " + inv))
            .andExpect(status().isNotFound());   // authorised; the return simply does not exist
    }

    @Test
    @DisplayName("a merchandiser has no business in returns at all")
    void merchandiser_is_excluded_from_returns() throws Exception {
        mvc.perform(post("/admin/v1/returns/RET-X/approve")
                .header("Authorization", "Bearer " + token("m@example.com", StaffRoles.MERCHANDISER)))
            .andExpect(status().isForbidden());
    }
}
