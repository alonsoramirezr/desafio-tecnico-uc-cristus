package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class EventoTest {

    private static final Instant HORA = Instant.parse("2026-12-16T09:12:00Z");

    @Test
    void creaCadaTipoDeEvento() {
        assertThat(crear("llegada", null, null)).isEqualTo(Result.ok(new Evento.Llegada("EV-1", "PAC-1", HORA)));
        assertThat(crear("triage", 3, null))
                .isEqualTo(Result.ok(new Evento.Triage("EV-1", "PAC-1", HORA, Categoria.C3)));
        assertThat(crear("inicio_atencion", null, "BOX-2"))
                .isEqualTo(Result.ok(new Evento.InicioAtencion("EV-1", "PAC-1", HORA, "BOX-2")));
        assertThat(crear("alta", null, null)).isEqualTo(Result.ok(new Evento.Alta("EV-1", "PAC-1", HORA)));
        assertThat(crear("hospitalizacion", null, null))
                .isEqualTo(Result.ok(new Evento.Hospitalizacion("EV-1", "PAC-1", HORA)));
    }

    @ParameterizedTest
    @CsvSource({"1, C1", "2, C2", "3, C3", "4, C4", "5, C5"})
    void convierteElNumeroDelTriageEnSuCategoria(int numero, Categoria categoria) {
        assertThat(crear("triage", numero, null))
                .isEqualTo(Result.ok(new Evento.Triage("EV-1", "PAC-1", HORA, categoria)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, 6, -1})
    void rechazaUnTriageSinCategoriaValida(Integer categoria) {
        assertThat(errorCode(crear("triage", categoria, null))).isEqualTo("CATEGORIA_INVALIDA");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "BOX 2", "<b>"})
    void rechazaUnInicioDeAtencionSinBoxValido(String box) {
        assertThat(errorCode(crear("inicio_atencion", null, box))).isEqualTo("BOX_INVALIDO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"fuga", "Llegada", " llegada", "3"})
    void rechazaTiposDesconocidos(String tipo) {
        assertThat(errorCode(crear(tipo, null, null))).isEqualTo("TIPO_DESCONOCIDO");
    }

    @Test
    void ignoraLosDatosQueElTipoNoNecesita() {
        assertThat(crear("llegada", 9, "<b>")).isEqualTo(Result.ok(new Evento.Llegada("EV-1", "PAC-1", HORA)));
    }

    private static Result<Evento> crear(String tipo, Integer categoria, String box) {
        return Evento.crear("EV-1", "PAC-1", tipo, HORA, categoria, box);
    }

    private static String errorCode(Result<Evento> result) {
        return ((Result.Failure<Evento>) result).errorCode();
    }
}
