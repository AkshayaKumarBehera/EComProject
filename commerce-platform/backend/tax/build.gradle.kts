// Tax is its own module because it answers to more than price.
//
// A tax figure depends on the market, the delivery destination, the product's
// tax category and the customer's tax context — and the destination especially
// is an address concern that has no business inside `pricing`. Leaving tax there
// would drag shipping addresses into the module that resolves a selling price.
dependencies {
    implementation(project(":shared"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
