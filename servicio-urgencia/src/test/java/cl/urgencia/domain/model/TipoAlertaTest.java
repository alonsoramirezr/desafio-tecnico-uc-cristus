package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TipoAlertaTest {

    @Test
    void reconoceUnTipoEscritoTalComoSeLlama() {
        assertThat(TipoAlerta.desde("SATURACION")).isEqualTo(Result.ok(TipoAlerta.SATURACION));
    }

    @ParameterizedTest
    @ValueSource(strings = {"saturacion", "Saturacion", " SATURACION", "", "TIEMPO_EXCEDIDO"})
    void rechazaCualquierOtroTexto(String tipo) {
        assertThat(TipoAlerta.desde(tipo))
                .isEqualTo(Result.fail("el tipo de alerta no existe", "TIPO_ALERTA_DESCONOCIDO"));
    }
}
