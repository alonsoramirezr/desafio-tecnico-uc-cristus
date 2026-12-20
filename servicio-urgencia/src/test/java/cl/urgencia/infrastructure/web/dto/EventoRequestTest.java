package cl.urgencia.infrastructure.web.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.Result;
import cl.urgencia.infrastructure.web.FechaHoraParser;
import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Usa el JsonMapper y el Validator del servicio, los mismos que aplicará @Valid en el controlador. */
@SpringBootTest
class EventoRequestTest extends PruebaConPostgres {

    private static final Path EVENTOS_ENTREGADOS = Path.of("../05_urgencia/eventos.jsonl");

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private Validator validator;

    @Autowired
    private FechaHoraParser fechaHoraParser;

    @Test
    void leeLosCamposDelJson() {
        EventoRequest request = leer("""
                {"event_id": "EV-1", "paciente_id": "PAC-1", "tipo": "triage",
                 "fecha_hora": "2026-12-16T06:12", "categoria": 3, "box": "BOX-2", "turno": "noche"}
                """);

        assertThat(request).isEqualTo(new EventoRequest("EV-1", "PAC-1", "triage", "2026-12-16T06:12", 3, "BOX-2"));
    }

    @Test
    void aceptaTodosLosEventosEntregados() throws IOException {
        List<String> lineas = Files.readAllLines(EVENTOS_ENTREGADOS);

        assertThat(lineas).hasSize(311);
        assertThat(lineas).allSatisfy(linea -> {
            EventoRequest request = leer(linea);
            assertThat(camposInvalidos(request)).isEmpty();
            assertThat(crearEvento(request)).isInstanceOf(Result.Success.class);
        });
    }

    @Test
    void exigeLosDatosComunes() {
        assertThat(camposInvalidos(leer("{}"))).containsExactlyInAnyOrder("eventId", "pacienteId", "tipo", "fechaHora");
        assertThat(camposInvalidos(new EventoRequest("", " ", " ", "", null, null)))
                .containsExactlyInAnyOrder("eventId", "pacienteId", "tipo", "fechaHora");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAC 1", "PAC_1", "PAC-1\n", "PAC-1;DROP", "<b>", "PAC-ñ", "../1"})
    void losCodigosSoloTienenLetrasNumerosYGuiones(String codigo) {
        assertThat(camposInvalidos(conCodigos(codigo))).containsExactlyInAnyOrder("eventId", "pacienteId");
    }

    @Test
    void losCodigosTienenHasta50Caracteres() {
        assertThat(camposInvalidos(conCodigos("A".repeat(50)))).isEmpty();
        assertThat(camposInvalidos(conCodigos("A".repeat(51)))).containsExactlyInAnyOrder("eventId", "pacienteId");
    }

    @ParameterizedTest
    @ValueSource(strings = {"3.0", "3.5", "\"3\"", "\"\"", "true", "[3]", "99999999999999999999"})
    void laCategoriaDebeSerUnNumeroEntero(String categoria) {
        assertThatThrownBy(() -> leer("{\"categoria\": " + categoria + "}")).isInstanceOf(JacksonException.class);
    }

    private EventoRequest leer(String json) {
        return jsonMapper.readValue(json, EventoRequest.class);
    }

    private List<String> camposInvalidos(EventoRequest request) {
        return validator.validate(request).stream()
                .map(error -> error.getPropertyPath().toString())
                .toList();
    }

    private Result<Evento> crearEvento(EventoRequest request) {
        Instant fechaHora = ((Result.Success<Instant>) fechaHoraParser.parse(request.fechaHora())).value();
        return Evento.crear(
                request.eventId(), request.pacienteId(), request.tipo(), fechaHora, request.categoria(), request.box());
    }

    private static EventoRequest conCodigos(String codigo) {
        return new EventoRequest(codigo, codigo, "llegada", "2026-12-16T06:12", null, null);
    }
}
