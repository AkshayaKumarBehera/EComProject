// Delivery had no owner: DeliveryMode logic lived across sales, store, app,
// promotion and retail, and the concept belonged to none of them. That is why
// "delivery methods vary by market" had nowhere obvious to land.
//
// This module owns what a delivery method IS and what it costs. Which methods a
// website or market offers stays with `store`, because that is configuration
// about a site rather than about delivery.
dependencies {
    implementation(project(":shared"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
}
