package cl.urgencia.infrastructure.carga;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Result;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CargadorEventosTest {

    private static final ZoneId CHILE = ZoneId.of("America/Santiago");
    private static final String LLEGADA = evento("EV-1", "2026-12-16T09:00");
    private static final String TARDE = evento("EV-2", "2026-12-16T12:01");
    private static final String SIN_HORA = "{\"event_id\": \"EV-3\", \"tipo\": \"llegada\"}";

    private final List<String> enviados = new ArrayList<>();

    @Test
    void cuentaCadaResultadoYExplicaLosRechazos() throws Exception {
        CargadorEventos cargador = new CargadorEventos(
                evento -> {
                    enviados.add(evento);
                    return switch (enviados.size()) {
                        case 1 -> new CargadorEventos.Respuesta(201, "{}");
                        case 2 -> new CargadorEventos.Respuesta(200, "{}");
                        case 3 ->
                            new CargadorEventos.Respuesta(
                                    422,
                                    "{\"event_id\":\"EV-9001\",\"codigo\":\"EGRESO_SIN_ATENCION\","
                                            + "\"motivo\":\"PAC-240 no está en atención\"}");
                        default -> new CargadorEventos.Respuesta(500, "{}");
                    };
                },
                CHILE);

        ResumenCarga resumen = cargador.cargar(List.of(LLEGADA, LLEGADA, TARDE, "", SIN_HORA), null);

        assertThat(resumen)
                .isEqualTo(new ResumenCarga(
                        1,
                        1,
                        List.of("EV-9001 EGRESO_SIN_ATENCION: PAC-240 no está en atención"),
                        List.of("HTTP 500: " + SIN_HORA)));
        assertThat(resumen.enviados()).isEqualTo(4);
        assertThat(resumen.texto()).contains("Eventos enviados: 4", "Rechazados: 1", "Sin procesar: 1");
    }

    @Test
    void conHastaOmiteLosPosterioresPeroEnviaLosQueNoTienenHoraLegible() throws Exception {
        CargadorEventos cargador = new CargadorEventos(
                evento -> {
                    enviados.add(evento);
                    return new CargadorEventos.Respuesta(201, "{}");
                },
                CHILE);

        cargador.cargar(List.of(LLEGADA, TARDE, SIN_HORA), Instant.parse("2026-12-16T12:00:00-03:00"));

        assertThat(enviados).containsExactly(LLEGADA, SIN_HORA);
    }

    @Test
    void justoEnElCorteSeEnvia() throws Exception {
        CargadorEventos cargador = new CargadorEventos(
                evento -> {
                    enviados.add(evento);
                    return new CargadorEventos.Respuesta(201, "{}");
                },
                CHILE);

        cargador.cargar(List.of(TARDE), Instant.parse("2026-12-16T12:01:00-03:00"));

        assertThat(enviados).containsExactly(TARDE);
    }

    @Test
    void leeLasOpcionesConValoresPorDefecto() {
        assertThat(OpcionesCarga.desde("--hasta=2026-12-16T12:00"))
                .isInstanceOfSatisfying(
                        Result.Success.class,
                        s -> assertThat(s.value())
                                .isEqualTo(new OpcionesCarga(
                                        java.nio.file.Path.of("05_urgencia/eventos.jsonl"),
                                        java.net.URI.create("http://localhost:8080/api/v1/"),
                                        CHILE,
                                        Instant.parse("2026-12-16T15:00:00Z"))));
        assertThat(OpcionesCarga.desde())
                .isInstanceOfSatisfying(
                        Result.Success.class,
                        s -> assertThat(((OpcionesCarga) s.value()).hasta()).isNull());
    }

    @Test
    void rechazaOpcionesInvalidas() {
        assertThat(OpcionesCarga.desde("--desde=2026-12-16T12:00")).isInstanceOf(Result.Failure.class);
        assertThat(OpcionesCarga.desde("--hasta")).isInstanceOf(Result.Failure.class);
        assertThat(OpcionesCarga.desde("--hasta=12:00"))
                .isEqualTo(Result.fail("--hasta: la fecha y hora no es válida", "FECHA_HORA_INVALIDA"));
        assertThat(OpcionesCarga.desde("--zona=Marte/Olimpo")).isInstanceOf(Result.Failure.class);
    }

    private static String evento(String eventId, String fechaHora) {
        return "{\"event_id\": \"%s\", \"paciente_id\": \"PAC-1\", \"tipo\": \"llegada\", \"fecha_hora\": \"%s\"}"
                .formatted(eventId, fechaHora);
    }
}
