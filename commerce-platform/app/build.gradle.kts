plugins { id("org.springframework.boot") }

dependencies {
    implementation(project(":shared"))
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

    testImplementation(rootProject.libs.testcontainers.postgres)
    testImplementation(rootProject.libs.testcontainers.junit)
}
