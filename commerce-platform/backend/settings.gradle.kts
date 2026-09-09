rootProject.name = "commerce-platform"

// Modular monolith: modules mirror bounded contexts 1:1.
// Dependency direction is enforced by ArchUnit, not by convention.
include(
    "shared",
    "store",
    "media",
    "catalog",
    "pricing",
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
    "app"
)
