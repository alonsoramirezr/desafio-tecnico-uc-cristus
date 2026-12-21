package cl.urgencia.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.urgencia.PruebaConPostgres;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;

/** Las tablas que crea Flyway y lo que la base garantiza por sí misma (T11). */
@SpringBootTest
class EsquemaTest extends PruebaConPostgres {

    @Test
    void flywayCreaLasTablasDesdeCero() {
        List<String> tablas = jdbcTemplate.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);

        assertThat(tablas)
                .contains(
                        "evento",
                        "persona",
                        "alerta",
                        "aviso",
                        "historial",
                        "control",
                        "solicitud_box",
                        "intento_camas",
                        "flyway_schema_history");
        assertThat(jdbcTemplate.queryForObject("select count(*) from control", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void laBaseRechazaUnEventIdRepetido() {
        insertarEvento("EV-1", null);

        assertThatThrownBy(() -> insertarEvento("EV-1", null)).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> insertarEvento("EV-1", "TRIAGE_REPETIDO")).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void soloElRechazoPorReutilizarloPuedeRepetirElEventId() {
        insertarEvento("EV-1", null);
        insertarEvento("EV-1", "EVENT_ID_REUTILIZADO");
        insertarEvento("EV-1", "EVENT_ID_REUTILIZADO");

        assertThat(jdbcTemplate.queryForObject("select count(*) from evento", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void laBaseRechazaUnaSegundaAlertaDeTiempoExcedidoOUnSegundoEscalamiento() {
        String alerta = "insert into alerta (tipo, hora, detalle, paciente_ids, paciente_id)"
                + " values ('TIEMPO_EXCEDIDO', now(), 'd', 'PAC-1', 'PAC-1')";
        String escalamiento =
                "insert into historial (paciente_id, hora, tipo, detalle) values ('PAC-1', now(), 'ESCALAMIENTO', 'd')";
        jdbcTemplate.update(alerta);
        jdbcTemplate.update(escalamiento);

        assertThatThrownBy(() -> jdbcTemplate.update(alerta)).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(escalamiento)).isInstanceOf(DuplicateKeyException.class);
    }

    private void insertarEvento(String eventId, String codigo) {
        jdbcTemplate.update("insert into evento (event_id, codigo) values (?, ?)", eventId, codigo);
    }
}
