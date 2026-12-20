package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TipoAlertaTest {

    @Test
    void reconoceUnTipoEscritoTalComoSeLlama() {
        assertThat(TipoAlerta.desde("SATURACION")).isEqualTo(Result.ok(TipoAlerta.SATURACION));
        assertThat(TipoAlerta.desde("TIEMPO_EXCEDIDO")).isEqualTo(Result.ok(TipoAlerta.TIEMPO_EXCEDIDO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"saturacion", "Saturacion", " SATURACION", "", "tiempo_excedido", "ESCALAMIENTO"})
    void rechazaCualquierOtroTexto(String tipo) {
        assertThat(TipoAlerta.desde(tipo))
                .isEqualTo(Result.fail("el tipo de alerta no existe", "TIPO_ALERTA_DESCONOCIDO"));
    }
}
