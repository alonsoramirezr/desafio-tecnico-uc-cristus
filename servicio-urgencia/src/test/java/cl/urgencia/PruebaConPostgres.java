package cl.urgencia;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base de las pruebas que levantan Spring: usan un PostgreSQL real en contenedor (plan.md, F1), compartido por todas, y
 * parten cada prueba con las tablas vacías. La revisión periódica y el procesador de camas se apagan para que cada prueba decida cuándo
 * revisar y procesar.
 */
@TestPropertySource(properties = {"urgencia.revision.activa=false", "urgencia.camas.procesador.activo=false"})
public abstract class PruebaConPostgres {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start(); // Testcontainers lo detiene al terminar las pruebas.
    }

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void baseDeDatos(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void vaciarTablas() {
        jdbcTemplate.execute(
                "truncate evento, persona, alerta, aviso, historial, solicitud_box, intento_camas restart identity");
        jdbcTemplate.execute(
                "update control set ultima_hora = null, pausa_camas_ms = null, proximo_intento_camas = null, camas_sin_respuesta = false");
        jdbcTemplate.execute("alter sequence orden_triage restart");
    }
}
