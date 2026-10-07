dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    // Resilience4j and the AWS SDK moved to 3PIntegration with the outbound-call
    // framework and the SNS/SQS publisher.
    implementation("org.springframework.boot:spring-boot-starter-actuator")
}
