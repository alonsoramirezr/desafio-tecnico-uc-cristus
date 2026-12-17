plugins {
    base
    id("com.diffplug.spotless") version "8.12.0"
    id("org.springframework.boot") version "4.2.0" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
}

repositories {
    mavenCentral()
}

spotless {
    java {
        target("*/src/**/*.java")
        palantirJavaFormat("2.103.0")
        removeUnusedImports()
    }
}

// Solo configuración de construcción. Los dos programas no comparten código:
// se comunican únicamente por HTTP (plan.md, B4).
subprojects {
    apply(plugin = "java")
    apply(plugin = "org.springframework.boot")
    apply(plugin = "io.spring.dependency-management")

    repositories {
        mavenCentral()
    }

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion = JavaLanguageVersion.of(21)
        }
    }

    dependencies {
        "implementation"("org.springframework.boot:spring-boot-starter-webmvc")
        "testImplementation"("org.springframework.boot:spring-boot-starter-webmvc-test")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }
}
