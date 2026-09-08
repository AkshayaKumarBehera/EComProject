dependencies {
    implementation(project(":shared"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // Auth comes from the SDK's own default credential chain (env, IAM role,
    // instance profile) — never from this application's configuration.
    implementation(rootProject.libs.aws.s3)
}
