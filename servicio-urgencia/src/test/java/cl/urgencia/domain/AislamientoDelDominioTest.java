package cl.urgencia.domain;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Date;

/** Las reglas deben poder probarse sin web, base de datos ni reloj (plan.md, B3 y J7). */
@AnalyzeClasses(packages = "cl.urgencia", importOptions = ImportOption.DoNotIncludeTests.class)
class AislamientoDelDominioTest {

    @ArchTest
    static final ArchRule soloUsaJavaPuro = classes()
            .that()
            .resideInAPackage("cl.urgencia.domain..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("cl.urgencia.domain..", "java.lang..", "java.util..", "java.time..");

    @ArchTest
    static final ArchRule noConsultaLaHoraDelSistema = noClasses()
            .that()
            .resideInAPackage("cl.urgencia.domain..")
            .should()
            .accessTargetWhere(consultaLaHoraDelSistema());

    /** La web solo llega a los datos a través del dominio. */
    @ArchTest
    static final ArchRule laWebNoUsaLaPersistencia = noClasses()
            .that()
            .resideInAPackage("cl.urgencia.infrastructure.web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("cl.urgencia.infrastructure.persistence..");

    private static DescribedPredicate<JavaAccess<?>> consultaLaHoraDelSistema() {
        return DescribedPredicate.describe("consulta la hora del sistema", acceso -> {
            JavaClass clase = acceso.getTargetOwner();
            String metodo = acceso.getName();
            return (clase.getPackageName().startsWith("java.time") && metodo.equals("now"))
                    || (clase.isEquivalentTo(java.time.Clock.class) && metodo.startsWith("system"))
                    || (clase.isEquivalentTo(System.class)
                            && (metodo.equals("currentTimeMillis") || metodo.equals("nanoTime")))
                    || clase.isEquivalentTo(Date.class);
        });
    }
}
