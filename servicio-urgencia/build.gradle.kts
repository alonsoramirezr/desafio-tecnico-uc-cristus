group = "cl.urgencia"

dependencies {
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")
}

tasks.test {
    // Las pruebas leen los archivos entregados: si cambian, deben ejecutarse de nuevo.
    inputs.dir(rootProject.file("05_urgencia"))
}
