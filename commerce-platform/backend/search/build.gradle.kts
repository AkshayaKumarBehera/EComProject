dependencies {
    implementation(project(":shared"))
    implementation(project(":store"))
    // Everything the document is built from, through published api packages.
    implementation(project(":catalog"))
    implementation(project(":pricing"))
    implementation(project(":inventory"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
