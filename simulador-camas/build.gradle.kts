group = "cl.camas"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // Genera /v3/api-docs y /swagger-ui.html a partir de las anotaciones de los controladores (spec.md, D70).
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0")
}
