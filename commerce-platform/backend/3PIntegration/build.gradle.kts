// Third-party integrations: every call that leaves the platform, and every
// provider-specific detail (credentials, signatures, wire formats).
//
// Business modules never depend on this one. Each declares a port in its own
// `api` package — PaymentGateway, FulfilmentDispatcher, ContentDirectory,
// StorageProvider, SearchClusterClient, WebhookSignatureVerifier,
// OutboxEventPublisher — and the adapters here implement them. `app` puts
// this module on the classpath so the adapters are found; nothing else names
// it. ModuleBoundaryTest enforces both directions.
dependencies {
    implementation(project(":shared"))
    // Ports only: ModuleBoundaryTest forbids reaching past their `api` packages.
    implementation(project(":payment"))
    implementation(project(":sales"))
    implementation(project(":content"))
    implementation(project(":media"))
    implementation(project(":search"))
    implementation(project(":user"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // ID-token verification: signature against the provider's published keys. The
    // starter brings Nimbus at the version the rest of the platform already signs
    // and verifies its own tokens with — user and shared take it the same way.
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation(rootProject.libs.resilience4j.spring.boot3)
    implementation(rootProject.libs.resilience4j.micrometer)
    // Resilience4j publishes its metrics through Micrometer, which arrives with actuator.
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation(rootProject.libs.aws.s3)
    implementation(rootProject.libs.aws.sns)
    implementation(rootProject.libs.aws.sqs)
}
