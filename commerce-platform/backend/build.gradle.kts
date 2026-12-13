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

    // The Boot BOM pins Testcontainers' core to 1.19.x, whose Docker client uses
    // an API version that current Docker Engines reject, so every container test
    // failed to start on newer CI runners. Boot reads this property when it
    // manages the version, which also covers the BOM the Boot plugin re-imports
    // in `app`. One version for every Testcontainers module, from the catalog.
    extra["testcontainers.version"] = rootProject.libs.versions.testcontainers.get()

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

    tasks.withType<Test> {
        useJUnitPlatform()
        // The integration suite holds several Spring contexts at once — Spring's
        // context cache keeps one per distinct property set, and two of them
        // additionally boot commerceapimocks in the same JVM to exercise real
        // HTTP. That is the design (a stubbed adapter would prove less), but it
        // costs heap, and the default was small enough that adding the content
        // integration tipped the worker into OutOfMemoryError rather than a
        // test failure — which reports as "could not complete execution" and
        // names no test.
        maxHeapSize = "2g"
    }
    tasks.withType<JavaCompile> { options.compilerArgs.add("-parameters") }
}
