package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PersonaTest {

    private static final Instant LLEGADA = Instant.parse("2026-12-16T09:00:00Z");
    private static final Instant TRIAGE = Instant.parse("2026-12-16T09:12:00Z");

    private final Persona recienLlegada = Persona.registrarLlegada(new Evento.Llegada("EV-1", "PAC-1", LLEGADA));

    @Test
    void alLlegarTodaviaNoTieneTriage() {
        assertThat(recienLlegada).isEqualTo(new Persona("PAC-1", Estado.LLEGO, LLEGADA, null, null, null, LLEGADA));
    }

    @Test
    void conElTriageQuedaEnEspera() {
        Result<Persona> result = recienLlegada.registrarTriage(triage("EV-2", Categoria.C3), 7);

        assertThat(result)
                .isEqualTo(
                        Result.ok(new Persona("PAC-1", Estado.EN_ESPERA, LLEGADA, Categoria.C3, TRIAGE, 7L, TRIAGE)));
    }

    @Test
    void rechazaUnSegundoTriage() {
        Persona enEspera = new Persona("PAC-1", Estado.EN_ESPERA, LLEGADA, Categoria.C3, TRIAGE, 7L, TRIAGE);

        Result<Persona> result = enEspera.registrarTriage(triage("EV-3", Categoria.C1), 8);

        assertThat(result).isEqualTo(Result.fail("PAC-1 ya tiene un triage registrado", "TRIAGE_REPETIDO"));
    }

    private static Evento.Triage triage(String eventId, Categoria categoria) {
        return new Evento.Triage(eventId, "PAC-1", TRIAGE, categoria);
    }
}
