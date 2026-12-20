package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Result;
import cl.urgencia.infrastructure.persistence.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlertaServiceImplTest {

    private static final Alerta PRIMERA = Alerta.saturacion(hora("07:14"), List.of("PAC-1", "PAC-2"));
    private static final Alerta SEGUNDA = Alerta.saturacion(hora("08:18"), List.of("PAC-3"));

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final AlertaServiceImpl service = new AlertaServiceImpl(repository);

    @Test
    void sinAlertasLaListaEstaVacia() {
        assertThat(service.listar(null)).isEqualTo(Result.ok(List.of()));
    }

    @Test
    void sinTipoEntregaTodasDeLaMasAntiguaALaMasReciente() {
        repository.saveAlerta(PRIMERA);
        repository.saveAlerta(SEGUNDA);

        assertThat(service.listar(null)).isEqualTo(Result.ok(List.of(PRIMERA, SEGUNDA)));
    }

    @Test
    void conTipoEntregaSoloLasDeEseTipo() {
        repository.saveAlerta(PRIMERA);
        repository.saveAlerta(SEGUNDA);

        assertThat(service.listar("SATURACION")).isEqualTo(Result.ok(List.of(PRIMERA, SEGUNDA)));
    }

    @Test
    void unTipoQueNoExisteSeRechazaAunqueNoHayaAlertas() {
        assertThat(service.listar("saturacion"))
                .isEqualTo(Result.fail("el tipo de alerta no existe", "TIPO_ALERTA_DESCONOCIDO"));
        assertThat(service.listar("")).isEqualTo(Result.fail("el tipo de alerta no existe", "TIPO_ALERTA_DESCONOCIDO"));
    }

    private static Instant hora(String hora) {
        return Instant.parse("2026-12-16T" + hora + ":00-03:00");
    }
}
