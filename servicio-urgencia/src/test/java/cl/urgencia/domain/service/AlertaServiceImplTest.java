package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlertaServiceImplTest {

    private static final Alerta PRIMERA = Alerta.saturacion(hora("07:14"), List.of("PAC-1", "PAC-2"));
    private static final Alerta SEGUNDA = Alerta.saturacion(hora("08:18"), List.of("PAC-3"));
    private static final Alerta DE_OTRO_TIPO = new Alerta(
            TipoAlerta.TIEMPO_EXCEDIDO, hora("07:30"), "PAC-4 espera 61 min > objetivo 60 min de C3", List.of("PAC-4"));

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
        repository.saveAlerta(DE_OTRO_TIPO);
        repository.saveAlerta(SEGUNDA);

        assertThat(service.listar("SATURACION")).isEqualTo(Result.ok(List.of(PRIMERA, SEGUNDA)));
        assertThat(service.listar("TIEMPO_EXCEDIDO")).isEqualTo(Result.ok(List.of(DE_OTRO_TIPO)));
        assertThat(service.listar(null)).isEqualTo(Result.ok(List.of(PRIMERA, DE_OTRO_TIPO, SEGUNDA)));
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
