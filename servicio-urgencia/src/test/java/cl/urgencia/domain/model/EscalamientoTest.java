package cl.urgencia.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EscalamientoTest {

    @ParameterizedTest
    @CsvSource({"C3, 60, 120", "C4, 120, 240", "C5, 240, 480"})
    void esperarJustoElDobleNoEscala(Categoria original, long objetivoMin, long esperaMin) {
        assertThat(Escalamiento.evaluar(original, esperaMin, objetivoMin)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"C3, 60, 121, C2", "C4, 120, 241, C3", "C5, 240, 481, C4"})
    void unMinutoMasQueElDobleSubeUnaCategoria(Categoria original, long objetivoMin, long esperaMin, Categoria hacia) {
        assertThat(Escalamiento.evaluar(original, esperaMin, objetivoMin))
                .contains(new Escalamiento(original, hacia, esperaMin, objetivoMin));
    }

    @ParameterizedTest
    @CsvSource({"C3, 60, C2", "C4, 120, C3", "C5, 240, C4"})
    void subeUnaSolaCategoriaAunqueSigaEsperando(Categoria original, long objetivoMin, Categoria hacia) {
        assertThat(Escalamiento.evaluar(original, 6000, objetivoMin))
                .map(Escalamiento::hacia)
                .contains(hacia);
    }

    @ParameterizedTest
    @CsvSource({"C1, 0", "C2, 10"})
    void c1YC2NoEscalan(Categoria original, long objetivoMin) {
        assertThat(Escalamiento.evaluar(original, 6000, objetivoMin)).isEmpty();
    }

    @Test
    void ca2ElMotivoExplicaLaSubida() {
        assertThat(Escalamiento.evaluar(Categoria.C4, 245, 120))
                .map(Escalamiento::motivo)
                .contains("escalada de C4 a C3: espera 245 min > 2 x 120 min");
    }
}
