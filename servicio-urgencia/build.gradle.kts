group = "cl.urgencia"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // Solo las anotaciones que describen la API. Es la versión que usa springdoc 3.3.0, que generará el Swagger.
    implementation("io.swagger.core.v3:swagger-annotations:3.0.0")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
}

tasks.test {
    // Las pruebas leen los archivos entregados: si cambian, deben ejecutarse de nuevo.
    inputs.dir(rootProject.file("05_urgencia"))
}
