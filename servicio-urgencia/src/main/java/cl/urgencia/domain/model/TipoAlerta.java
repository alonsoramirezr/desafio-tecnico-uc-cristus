package cl.urgencia.domain.model;

import java.util.Arrays;

public enum TipoAlerta {
    SATURACION,
    TIEMPO_EXCEDIDO,
    PENDIENTE_BOX;

    /** Reconoce el tipo solo si se escribe tal como se llama, igual que los tipos de evento. */
    public static Result<TipoAlerta> desde(String tipo) {
        return Arrays.stream(values())
                .filter(conocido -> conocido.name().equals(tipo))
                .findFirst()
                .map(Result::ok)
                .orElseGet(() -> Result.fail("el tipo de alerta no existe", "TIPO_ALERTA_DESCONOCIDO"));
    }
}
