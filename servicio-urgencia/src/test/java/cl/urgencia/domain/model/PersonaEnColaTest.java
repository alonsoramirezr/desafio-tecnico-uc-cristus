package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PersonaEnColaTest {

    private static final Instant TRIAGE = Instant.parse("2026-12-16T09:12:00Z");

    private static final TiemposObjetivo TIEMPOS = new TiemposObjetivo(Map.of(
            Categoria.C1, Duration.ZERO,
            Categoria.C2, Duration.ofMinutes(10),
            Categoria.C3, Duration.ofMinutes(60),
            Categoria.C4, Duration.ofMinutes(120),
            Categoria.C5, Duration.ofMinutes(240)));

    @ParameterizedTest
    @CsvSource({
        "C1, 0, false", "C1, 1, true",
        "C2, 10, false", "C2, 11, true",
        "C3, 60, false", "C3, 61, true",
        "C4, 120, false", "C4, 121, true",
        "C5, 240, false", "C5, 241, true"
    })
    void esperarJustoElObjetivoNoEsExcederlo(Categoria categoria, long minutos, boolean excedio) {
        PersonaEnCola personaEnCola =
                PersonaEnCola.en(TRIAGE.plus(Duration.ofMinutes(minutos)), persona(categoria), TIEMPOS);

        assertThat(personaEnCola.esperaMin()).isEqualTo(minutos);
        assertThat(personaEnCola.excedioObjetivo()).isEqualTo(excedio);
    }

    @Test
    void losSegundosDeUnMinutoIncompletoNoCuentan() {
        PersonaEnCola personaEnCola =
                PersonaEnCola.en(TRIAGE.plusSeconds(60 * 60 + 59), persona(Categoria.C3), TIEMPOS);

        assertThat(personaEnCola.esperaMin()).isEqualTo(60);
        assertThat(personaEnCola.excedioObjetivo()).isFalse();
    }

    @Test
    void quienEscalaTieneOtraCategoriaEfectivaYConservaLaOriginal() {
        PersonaEnCola personaEnCola =
                PersonaEnCola.en(TRIAGE.plus(Duration.ofMinutes(245)), persona(Categoria.C4), TIEMPOS);

        assertThat(personaEnCola.categoriaEfectiva()).isEqualTo(Categoria.C3);
        assertThat(personaEnCola.persona().categoria()).isEqualTo(Categoria.C4);
        assertThat(personaEnCola.escalamiento()).contains(new Escalamiento(Categoria.C4, Categoria.C3, 245, 120));
    }

    @Test
    void quienNoEscalaConservaSuCategoria() {
        // 240 minutos y 59 segundos: el minuto incompleto no cuenta (D29).
        PersonaEnCola personaEnCola =
                PersonaEnCola.en(TRIAGE.plusSeconds(240 * 60 + 59), persona(Categoria.C4), TIEMPOS);

        assertThat(personaEnCola.categoriaEfectiva()).isEqualTo(Categoria.C4);
        assertThat(personaEnCola.escalamiento()).isEmpty();
    }

    private static Persona persona(Categoria categoria) {
        return new Persona("PAC-1", Estado.EN_ESPERA, TRIAGE.minusSeconds(720), categoria, TRIAGE, 1L, TRIAGE);
    }
}
