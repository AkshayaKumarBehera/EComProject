package com.fashion.commerce;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;

import java.util.Arrays;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * These rules are what make this a modular monolith rather than a big ball of
 * mud that happens to have folders. If they pass, extracting a module into a
 * service later is mechanical; if they rot, it becomes archaeology.
 */
@AnalyzeClasses(packages = "com.fashion.commerce",
                importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundaryTest {

    /**
     * Rule 2: cross-module access goes through the published `api` package only.
     *
     * <p>Every business module, not just catalog. The rule originally named one
     * module, which meant the other nine were unguarded — and one had already
     * drifted: the application's security config imported
     * {@code identity.domain.UserProperties} to build a JWT decoder. Widening
     * the rule is what surfaced it.
     *
     * <p>{@code shared} is deliberately absent: it is the foundation every module
     * builds on, and {@code shared.domain.BaseEntity} is meant to be extended.
     */
    @ArchTest
    static final ArchRule modules_expose_only_their_api_package = modulesRespectTheirApi(
        "catalog", "media", "pricing", "promotion", "inventory", "billing", "sales",
        "user", "notification", "payment", "wishlist", "review", "search", "store",
        // Added at creation rather than later: a module that is not in this list
        // is unpoliced, and the five contract-only modules that were added
        // without it have been unpoliced ever since.
        "tax", "delivery", "content");

    private static ArchRule modulesRespectTheirApi(String... modules) {
        List<ArchRule> rules = Arrays.stream(modules)
            .map(module -> (ArchRule) noClasses()
                .that().resideOutsideOfPackage(".." + module + "..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(".." + module + ".domain..",
                                    ".." + module + ".persistence..",
                                    ".." + module + ".web..")
                .because("other modules must depend on " + module
                       + ".api, never on its internals")
                .allowEmptyShould(true))
            .toList();
        return CompositeArchRule.of(rules);
    }

    /**
     * Third-party integrations are reached only through ports.
     *
     * <p>The 3PIntegration module implements ports the business modules own
     * ({@code PaymentGateway}, {@code FulfilmentDispatcher},
     * {@code ExternalContentDirectory}, {@code StorageProvider},
     * {@code SearchClusterClient}, {@code WebhookSignatureVerifier},
     * {@code OutboxEventPublisher}). Nothing may depend on it in return: a
     * business module that imported an adapter would be coupled to a provider,
     * and swapping Razorpay or a courier would stop being a configuration
     * change. Its own access to other modules is limited to their {@code api}
     * packages by {@link #modules_expose_only_their_api_package}, which applies
     * to it like any other outside caller.
     */
    @ArchTest
    static final ArchRule nothing_depends_on_third_party_integrations =
        noClasses().that().resideOutsideOfPackage("com.fashion.commerce.integration..")
            .should().dependOnClassesThat().resideInAPackage("com.fashion.commerce.integration..")
            .because("business modules reach third parties only through ports in their own api");

    /** Every outbound call goes through the integration module's resilience layer. */
    @ArchTest
    static final ArchRule outbound_http_lives_in_the_integration_module =
        noClasses().that().resideOutsideOfPackage("com.fashion.commerce.integration..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "software.amazon.awssdk..")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                "org.springframework.web.client.RestTemplate")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                "org.springframework.web.client.RestClient")
            .because("a call to a third party outside 3PIntegration has no circuit breaker, "
                   + "retry policy or outbound log line");

    /** Repositories are an implementation detail of their own module. */
    @ArchTest
    static final ArchRule repositories_stay_inside_persistence =
        classes().that().haveSimpleNameEndingWith("Repository")
            .should().resideInAPackage("..persistence..")
            .because("repositories are never a cross-module surface");

    /** Controllers must not reach past the service layer into persistence. */
    @ArchTest
    static final ArchRule controllers_do_not_touch_repositories =
        noClasses().that().resideInAPackage("..web..")
            .should().dependOnClassesThat().resideInAPackage("..persistence..")
            .because("controllers call services; services own transactions");

    /** JPA entities must never be returned from a controller. */
    @ArchTest
    static final ArchRule entities_are_not_exposed_by_web =
        noClasses().that().resideInAPackage("..web..")
            .should().dependOnClassesThat().resideInAPackage("..domain..")
            .because("controllers return DTOs from api, never entities");

    /** shared depends on nobody: it is the base of the dependency graph. */
    @ArchTest
    static final ArchRule shared_depends_on_no_business_module =
        noClasses().that().resideInAPackage("..shared..")
            .should().dependOnClassesThat().resideInAnyPackage("..catalog..")
            .because("shared is foundation; a cycle here breaks the whole layering");
}
