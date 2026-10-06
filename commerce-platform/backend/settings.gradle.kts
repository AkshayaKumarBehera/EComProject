rootProject.name = "commerce-platform"

// Modular monolith: modules mirror bounded contexts 1:1.
// Dependency direction is enforced by ArchUnit, not by convention.
include(
    "shared",
    "store",
    "media",
    "catalog",
    "pricing",
    "tax",
    "delivery",
    "content",
    "promotion",
    "inventory",
    "billing",
    "sales",
    "user",
    "notification",
    "payment",
    "wishlist",
    "review",
    "search",
    // Every third-party integration — payment gateways, couriers and vendors,
    // the headless CMS, object storage, cloud events, the search cluster —
    // behind ports the business modules own. See 3PIntegration/build.gradle.kts.
    "3PIntegration",
    // Future-facing bounded contexts. They currently expose contracts only;
    // keeping them separate prevents channel or reporting concerns leaking
    // into catalog, sales, or user as they are implemented.
    "crmloyalty",
    "analytics",
    "recommendation",
    "marketplace",
    "retail",
    "app",
    // Standalone mock server for external APIs. Deliberately last, and nothing
    // in the platform depends on it: it runs as its own application on its own
    // port, and a module that could import it would be a module that could
    // accidentally ship a mock into production.
    "commerceapimocks"
)
