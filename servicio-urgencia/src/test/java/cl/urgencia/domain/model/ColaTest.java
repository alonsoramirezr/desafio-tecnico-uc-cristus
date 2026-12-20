package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;

class ColaTest {

    private static final TiemposObjetivo TIEMPOS = new TiemposObjetivo(Map.of(
            Categoria.C1, Duration.ZERO,
            Categoria.C2, Duration.ofMinutes(10),
            Categoria.C3, Duration.ofMinutes(60),
            Categoria.C4, Duration.ofMinutes(120),
            Categoria.C5, Duration.ofMinutes(240)));

    @RepeatedTest(20)
    void ordenaIgualSinImportarComoLleguenLasPersonas(RepetitionInfo repeticion) {
        List<Persona> personas = new ArrayList<>(List.of(
                persona("PAC-229", Categoria.C2, "09:09", "09:20", 3), // empata en triage y llegó antes
                persona("PAC-232", Categoria.C2, "09:15", "09:20", 2),
                persona("PAC-101", Categoria.C3, "09:55", "10:00", 4),
                persona("PAC-104", Categoria.C4, "06:55", "07:00", 1), // espera más que PAC-102
                persona("PAC-102", Categoria.C4, "10:00", "10:05", 5)));
        Collections.shuffle(personas, new Random(repeticion.getCurrentRepetition()));

        // A las 11:05, PAC-104 lleva 245 minutos y sube a C3.
        assertThat(ordenadasA("11:05", personas))
                .extracting(Persona::pacienteId)
                .containsExactly("PAC-229", "PAC-232", "PAC-104", "PAC-101", "PAC-102");
    }

    @Test
    void esperarDesdeAntesPesaMasQueHaberLlegadoAntes() {
        Persona llegoAntes = persona("PAC-1", Categoria.C3, "09:00", "09:30", 2);
        Persona esperaDesdeAntes = persona("PAC-2", Categoria.C3, "09:05", "09:20", 1);

        assertThat(ordenadasA("09:40", List.of(llegoAntes, esperaDesdeAntes)))
                .containsExactly(esperaDesdeAntes, llegoAntes);
    }

    @Test
    void siEmpatanEnTodoVaPrimeroElTriageRegistradoAntes() {
        Persona segunda = persona("PAC-1", Categoria.C3, "09:00", "09:10", 2);
        Persona primera = persona("PAC-2", Categoria.C3, "09:00", "09:10", 1);

        assertThat(ordenadasA("09:40", List.of(segunda, primera))).containsExactly(primera, segunda);
    }

    @Test
    void siEmpatanEnTriageVaPrimeroLaC2OriginalYNoLaC3Escalada() {
        Persona c3Escalada = persona("PAC-1", Categoria.C3, "08:00", "09:00", 1); // llegó y se registró antes
        Persona c2Original = persona("PAC-2", Categoria.C2, "08:30", "09:00", 2);

        assertThat(ordenadasA("11:01", List.of(c3Escalada, c2Original))).containsExactly(c2Original, c3Escalada);
    }

    @Test
    void unaC3EscaladaPasaDelanteDeUnaC2QueEsperaMenos() {
        Persona c2Original = persona("PAC-1", Categoria.C2, "09:50", "10:00", 2);
        Persona c3Escalada = persona("PAC-2", Categoria.C3, "08:50", "09:00", 1);

        assertThat(ordenadasA("11:00", List.of(c3Escalada, c2Original))).containsExactly(c2Original, c3Escalada);
        assertThat(ordenadasA("11:01", List.of(c3Escalada, c2Original))).containsExactly(c3Escalada, c2Original);
    }

    private static List<Persona> ordenadasA(String hora, List<Persona> enEspera) {
        return Cola.en(hora(hora), enEspera, TIEMPOS).personas().stream()
                .map(PersonaEnCola::persona)
                .toList();
    }

    private static Persona persona(
            String pacienteId, Categoria categoria, String llegada, String triage, long ordenTriage) {
        return new Persona(
                pacienteId, Estado.EN_ESPERA, hora(llegada), categoria, hora(triage), ordenTriage, hora(triage));
    }

    private static Instant hora(String hora) {
        return Instant.parse("2026-12-16T" + hora + ":00Z");
    }
}
