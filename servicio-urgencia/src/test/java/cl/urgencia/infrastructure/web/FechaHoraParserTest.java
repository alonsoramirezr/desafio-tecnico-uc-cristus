package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Result;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FechaHoraParserTest {

    private final FechaHoraParser parser = new FechaHoraParser(ZoneId.of("America/Santiago"));

    @ParameterizedTest
    @CsvSource({
        "2026-12-16T11:05, 2026-12-16T14:05:00Z", // verano, UTC-3
        "2026-07-01T11:05, 2026-07-01T15:05:00Z", // invierno, UTC-4
        "2026-12-16T11:05:30, 2026-12-16T14:05:30Z",
        "2026-12-16T11:05-03:00, 2026-12-16T14:05:00Z",
        "2026-12-16T14:05Z, 2026-12-16T14:05:00Z"
    })
    void leeHorasConYSinZona(String texto, Instant esperado) {
        assertThat(parser.parse(texto)).isEqualTo(Result.ok(esperado));
    }

    @Test
    void siLaHoraOcurrioDosVecesUsaLaPrimera() {
        // El 4 de abril de 2026, de 23:00 a 24:00 ocurrió en UTC-3 y luego en UTC-4 (D24).
        assertThat(parser.parse("2026-04-04T23:30")).isEqualTo(Result.ok(Instant.parse("2026-04-05T02:30:00Z")));
    }

    @Test
    void correALaHoraSiguienteUnaHoraQueNoExistio() {
        // El 6 de septiembre de 2026 el reloj saltó de las 00:00 a la 01:00: las 00:30 pasan a ser la 01:30 (D30).
        assertThat(parser.parse("2026-09-06T00:30")).isEqualTo(Result.ok(Instant.parse("2026-09-06T04:30:00Z")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "ayer",
                "20261216",
                "2026-12-16",
                "11:05",
                "16-12-2026T11:05",
                "2026-02-30T10:00",
                "2026-12-16T25:00"
            })
    void rechazaTextosQueNoSonUnaHora(String texto) {
        assertThat(errorCode(texto)).isEqualTo("FECHA_HORA_INVALIDA");
    }

    private String errorCode(String texto) {
        return ((Result.Failure<Instant>) parser.parse(texto)).errorCode();
    }
}
