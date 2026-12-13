plugins { id("org.springframework.boot") }

dependencies {
    implementation(project(":shared"))
    implementation(project(":store"))
    implementation(project(":media"))
    implementation(project(":catalog"))
    implementation(project(":pricing"))
    implementation(project(":tax"))
    implementation(project(":delivery"))
    implementation(project(":content"))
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
    // On the classpath so its adapters are found; nothing in app names it.
    implementation(project(":3PIntegration"))
    implementation(project(":crmloyalty"))
    implementation(project(":analytics"))
    implementation(project(":recommendation"))
    implementation(project(":marketplace"))
    implementation(project(":retail"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    // GraphQL over the same services as the REST API, for the storefront and
    // for AI agents that discover the schema by introspection.
    implementation("org.springframework.boot:spring-boot-starter-graphql")
    // Carries the store context to whichever thread a GraphQL resolver runs on.
    implementation("io.micrometer:context-propagation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Commerce-context resolution ran 21 configuration queries on every
    // storefront request before this; see CommerceConfigurationCaches.
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation(rootProject.libs.caffeine)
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

    // TEST SCOPE ONLY. The end-to-end resilience suite starts the mock server
    // in its own Spring context on a real port and has the platform's own
    // adapters call it over HTTP — which is the only way to prove the whole
    // chain composes. Deliberately not an implementation dependency: nothing
    // in src/main may reference this module, and the bootJar must never carry
    // it.
    testImplementation(project(":commerceapimocks"))
    // The E2E suite asserts on breaker state directly.
    testImplementation(rootProject.libs.resilience4j.spring.boot3)
}

tasks.test {
    useJUnitPlatform {
        // The search-engine suites boot real OpenSearch and Elasticsearch nodes
        // (over a gigabyte each), so they are not part of the default build.
        // Run them with: ./gradlew :app:test -PsearchEngines  — CI does, in its
        // own job.
        if (project.hasProperty("searchEngines")) includeTags("search-engine")
        else excludeTags("search-engine")
    }
}
