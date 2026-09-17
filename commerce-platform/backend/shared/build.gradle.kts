dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation(rootProject.libs.resilience4j.spring.boot3)
    implementation(rootProject.libs.resilience4j.micrometer)
    // Resilience4j publishes its metrics through Micrometer, which arrives with
    // actuator — shared needs it on the classpath to register them.
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation(rootProject.libs.aws.sns)
    implementation(rootProject.libs.aws.sqs)
}
