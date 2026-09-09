plugins { id("org.springframework.boot") }

dependencies {
    implementation(project(":shared"))
    implementation(project(":store"))
    implementation(project(":media"))
    implementation(project(":catalog"))
    implementation(project(":pricing"))
    implementation(project(":promotion"))
    implementation(project(":inventory"))
    implementation(project(":billing"))
    implementation(project(":sales"))
    implementation(project(":user"))
    implementation(project(":notification"))
    implementation(project(":payment"))
    implementation(project(":wishlist"))
    implementation(project(":review"))
    implementation(project(":search"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation(rootProject.libs.flyway.core)
    implementation(rootProject.libs.flyway.postgres)
    implementation(rootProject.libs.springdoc)
    runtimeOnly(rootProject.libs.postgresql)
    // Only exercised behind the "prod" Spring profile in logback-spring.xml —
    // see its own comment for why JSON output is opt-in rather than the
    // default even in this dependency's presence.
    runtimeOnly(rootProject.libs.logstash.encoder)

    testImplementation(rootProject.libs.testcontainers.postgres)
    testImplementation(rootProject.libs.testcontainers.junit)
    // Compile-time only for JsonLoggingProfileIT to assert against — the
    // running app still only needs it at runtime, and only under "prod".
    testImplementation(rootProject.libs.logstash.encoder)
}
