package com.fashion.commerce.it;

import com.fashion.commerce.catalog.api.*;
import com.fashion.commerce.shared.error.BusinessException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Wave-1 parity: "category attribute templates are inherited and enforced".
 *
 * <p>The inheritance is the part worth testing. Declaring country_of_origin once
 * on the root and having it bind on a leaf four levels down is what stops the
 * template table growing to one row per category per attribute — which is the
 * shape SAP's classification system degenerates into.
 */
class AttributeTemplateIT extends AbstractIntegrationTest {

    @Autowired AttributeService attributes;
    @Autowired CategoryService categories;
    @Autowired ProductPublishingService publishing;

    UUID fabric, origin, weight;

    @BeforeEach
    void template() {
        categories.create("root");
        categories.create("ethnic");
        categories.create("sarees");
        categories.addParent("ethnic", "root");
        categories.addParent("sarees", "ethnic");

        fabric = fixtures.attribute("fabric", "ENUM", false, "cotton", "silk", "georgette");
        origin = fixtures.attribute("country_of_origin", "STRING", false);
        weight = fixtures.attribute("fabric_weight", "NUMBER", false);

        // mandatory on the ROOT — every descendant must satisfy it
        fixtures.categoryAttribute(fixtures.categoryId("root"), origin, true);
        // optional here, mandatory deeper down
        fixtures.categoryAttribute(fixtures.categoryId("ethnic"), fabric, false);
        fixtures.categoryAttribute(fixtures.categoryId("sarees"), fabric, true);
        fixtures.categoryAttribute(fixtures.categoryId("sarees"), weight, false);

        fixtures.product("SAREE-001");
        categories.assignProduct("SAREE-001", "sarees");
    }

    @Test
    @DisplayName("a leaf category's template includes attributes declared on its ancestors")
    void template_is_inherited() {
        assertThat(attributes.templateFor("sarees"))
            .extracting(AttributeRequirement::code)
            .containsExactlyInAnyOrder("fabric", "country_of_origin", "fabric_weight");
    }

    @Test
    @DisplayName("when two ancestors disagree, mandatory wins over optional")
    void mandatory_wins_the_merge() {
        assertThat(attributes.templateFor("sarees"))
            .filteredOn(r -> r.code().equals("fabric"))
            .singleElement()
            .extracting(AttributeRequirement::mandatory)
            .as("declared optional on ethnic, mandatory on sarees — the stricter one binds")
            .isEqualTo(true);
    }

    @Test
    @DisplayName("validation names every missing mandatory attribute, not just the first")
    void validation_reports_all_missing() {
        assertThatThrownBy(() -> attributes.validate("SAREE-001"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("fabric")
            .hasMessageContaining("country_of_origin");
    }

    @Test
    @DisplayName("validation passes once every mandatory attribute has a value")
    void validation_passes_when_complete() {
        attributes.setValue("SAREE-001", "fabric", AttributeValue.option("silk"));
        attributes.setValue("SAREE-001", "country_of_origin", AttributeValue.text("India"));

        assertThatNoException().isThrownBy(() -> attributes.validate("SAREE-001"));
    }

    @Test
    @DisplayName("a value whose type contradicts the declaration is rejected")
    void type_mismatch_is_rejected() {
        assertThatThrownBy(() ->
            attributes.setValue("SAREE-001", "fabric_weight", AttributeValue.text("heavy")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("declared NUMBER");
    }

    @Test
    @DisplayName("an option outside the declared vocabulary is rejected")
    void unknown_option_is_rejected() {
        assertThatThrownBy(() ->
            attributes.setValue("SAREE-001", "fabric", AttributeValue.option("polyester")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("not a valid option");
    }

    @Test
    @DisplayName("appending to a single-valued attribute is rejected")
    void single_valued_rejects_append() {
        assertThatThrownBy(() ->
            attributes.addValue("SAREE-001", "fabric", AttributeValue.option("silk")))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("single-valued");
    }

    @Test
    @DisplayName("a multi-valued attribute accumulates values")
    void multi_valued_accumulates() {
        fixtures.attribute("occasion", "ENUM", true, "festive", "wedding", "casual");

        attributes.addValue("SAREE-001", "occasion", AttributeValue.option("festive"));
        attributes.addValue("SAREE-001", "occasion", AttributeValue.option("wedding"));

        assertThat(attributes.valuesFor("SAREE-001", "en-IN"))
            .filteredOn(a -> a.code().equals("occasion"))
            .singleElement()
            .extracting(ProductAttribute::values)
            .isEqualTo(java.util.List.of("festive", "wedding"));
    }

    @Test
    @DisplayName("setValue replaces rather than accumulating")
    void set_value_replaces() {
        attributes.setValue("SAREE-001", "fabric", AttributeValue.option("cotton"));
        attributes.setValue("SAREE-001", "fabric", AttributeValue.option("silk"));

        assertThat(attributes.valuesFor("SAREE-001", "en-IN"))
            .filteredOn(a -> a.code().equals("fabric"))
            .singleElement()
            .extracting(ProductAttribute::values)
            .isEqualTo(java.util.List.of("silk"));
    }

    @Test
    @DisplayName("publishing is blocked while mandatory attributes are missing")
    void publish_is_gated_on_validation() {
        fixtures.store("IN-WEB");

        assertThatThrownBy(() -> publishing.publish("SAREE-001", "IN-WEB"))
            .isInstanceOf(BusinessException.class)
            .hasMessageContaining("missing mandatory attributes");

        attributes.setValue("SAREE-001", "fabric", AttributeValue.option("silk"));
        attributes.setValue("SAREE-001", "country_of_origin", AttributeValue.text("India"));

        assertThatNoException().isThrownBy(() -> publishing.publish("SAREE-001", "IN-WEB"));
        assertThat(publishing.isVisibleIn("SAREE-001", "IN-WEB")).isTrue();
    }
}
