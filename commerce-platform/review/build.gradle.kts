dependencies {
    implementation(project(":shared"))
    // Reviews are about products, but only a delivered order makes one
    // trustworthy — so catalog for the product and sales for the purchase,
    // both through published api packages.
    implementation(project(":catalog"))
    implementation(project(":sales"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
