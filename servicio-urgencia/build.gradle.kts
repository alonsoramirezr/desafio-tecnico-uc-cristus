group = "cl.urgencia"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    // Solo las anotaciones que describen la API. Es la versión que usa springdoc 3.3.0, que generará el Swagger.
    implementation("io.swagger.core.v3:swagger-annotations:3.0.0")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
}

tasks.test {
    // Las pruebas leen los archivos entregados: si cambian, deben ejecutarse de nuevo.
    inputs.dir(rootProject.file("05_urgencia"))
}

// Envía eventos.jsonl al servicio, que debe estar corriendo (plan.md, A4).
// Uso: ./gradlew cargarEventos --args="--hasta=2026-12-16T12:00"
tasks.register<JavaExec>("cargarEventos") {
    group = "urgencia"
    description = "Envía los eventos de un archivo JSONL al servicio por la API y muestra un resumen"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "cl.urgencia.infrastructure.carga.CargadorEventos"
    workingDir = rootProject.projectDir
}
