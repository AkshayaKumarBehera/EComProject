dependencies {
    implementation(project(":shared"))
    implementation(project(":store"))
    implementation(project(":catalog"))
    implementation(project(":pricing"))
    implementation(project(":promotion"))
    implementation(project(":inventory"))
    implementation(project(":billing"))
    implementation(project(":payment"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation(rootProject.libs.resilience4j.spring.boot3)
}
