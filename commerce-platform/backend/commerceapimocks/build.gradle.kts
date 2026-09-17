plugins { id("org.springframework.boot") }

// Standalone: this produces its own bootJar and its own main(). It depends on
// no platform module, and no platform module depends on it — the one structural
// guarantee that keeps a mock out of production.
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation(rootProject.libs.springdoc)
}
