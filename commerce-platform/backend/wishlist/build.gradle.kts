dependencies {
    implementation(project(":shared"))
    // Reads products and prices, and hands items to the cart — all through
    // published api packages, never another module's internals.
    implementation(project(":catalog"))
    implementation(project(":pricing"))
    implementation(project(":sales"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
