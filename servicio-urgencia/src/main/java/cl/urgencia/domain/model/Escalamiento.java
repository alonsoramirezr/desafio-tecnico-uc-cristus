package cl.urgencia.domain.model;

import java.util.Optional;

/** La subida de una categoría por esperar más del doble del objetivo (FR10 y FR11). */
public record Escalamiento(Categoria desde, Categoria hacia, long esperaMin, long objetivoMin) {

    private static final int VECES_EL_OBJETIVO = 2;

    /** Siempre parte de la categoría original, por eso nadie puede subir dos veces. */
    public static Optional<Escalamiento> evaluar(Categoria original, long esperaMin, long objetivoMin) {
        return switch (original) {
            case C1, C2 -> Optional.empty();
            case C3, C4, C5 ->
                esperaMin > VECES_EL_OBJETIVO * objetivoMin
                        ? Optional.of(new Escalamiento(original, original.masGrave(), esperaMin, objetivoMin))
                        : Optional.empty();
        };
    }

    public String motivo() {
        return "escalada de %s a %s: espera %d min > %d x %d min"
                .formatted(desde, hacia, esperaMin, VECES_EL_OBJETIVO, objetivoMin);
    }
}
