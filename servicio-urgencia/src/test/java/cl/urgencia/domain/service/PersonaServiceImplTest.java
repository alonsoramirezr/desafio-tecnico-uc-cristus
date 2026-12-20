package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** El registro de una persona (FR26 y D43). */
class PersonaServiceImplTest {

    private static final EntradaHistorial LLEGADA = new EntradaHistorial(
            "PAC-1", Instant.parse("2026-12-16T12:00:00Z"), TipoEntrada.CAMBIO_ESTADO, "llegada: LLEGO", "EV-1");
    private static final EntradaHistorial DE_OTRA = new EntradaHistorial(
            "PAC-2", Instant.parse("2026-12-16T12:01:00Z"), TipoEntrada.CAMBIO_ESTADO, "llegada: LLEGO", "EV-2");
    private static final EntradaHistorial RECHAZO = new EntradaHistorial(
            "PAC-1", null, TipoEntrada.RECHAZO, "FECHA_HORA_INVALIDA: fecha_hora no es válida", "EV-3");

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final PersonaServiceImpl service = new PersonaServiceImpl(repository);

    @Test
    void devuelveSoloLasEntradasDeLaPersonaEnElOrdenEnQueSeRegistraron() {
        repository.saveHistorial(LLEGADA);
        repository.saveHistorial(DE_OTRA);
        repository.saveHistorial(RECHAZO);

        assertThat(service.registro("PAC-1")).isEqualTo(Result.ok(List.of(LLEGADA, RECHAZO)));
    }

    @Test
    void unaPersonaSinRegistroNoExiste() {
        repository.saveHistorial(DE_OTRA);

        assertThat(service.registro("PAC-1"))
                .isEqualTo(Result.fail("la persona no tiene registro", "PERSONA_NO_ENCONTRADA"));
    }

    @Test
    void unCodigoInvalidoSeRechazaSinConsultar() {
        Result<List<EntradaHistorial>> esperado =
                Result.fail("paciente_id debe tener de 1 a 50 letras, números o guiones", "PACIENTE_ID_INVALIDO");

        assertThat(service.registro("PAC 1")).isEqualTo(esperado);
        assertThat(service.registro("P".repeat(51))).isEqualTo(esperado);
        assertThat(service.registro(null)).isEqualTo(esperado);
    }
}
