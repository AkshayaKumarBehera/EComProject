plugins {
    java
    alias(libs.plugins.springBoot) apply false
    alias(libs.plugins.springDepMgmt)
}

allprojects {
    group = "com.fashion.commerce"
    version = "0.1.0-SNAPSHOT"
    repositories { mavenCentral() }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "io.spring.dependency-management")

    java {
        toolchain { languageVersion = JavaLanguageVersion.of(21) }
    }

    the<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension>().apply {
        imports {
            mavenBom(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)
        }
    }

    dependencies {
        "compileOnly"("org.projectlombok:lombok")
        "annotationProcessor"("org.projectlombok:lombok")
        "testImplementation"("org.springframework.boot:spring-boot-starter-test")
        "testImplementation"(rootProject.libs.archunit)
    }

    tasks.withType<Test> { useJUnitPlatform() }
    tasks.withType<JavaCompile> { options.compilerArgs.add("-parameters") }
}
