package cl.urgencia.domain.model;

import java.util.List;

/**
 * Lo que resultó de recibir un evento, con las alertas que emitió y las advertencias que dejó (FR6). Si es un
 * duplicado, {@code registrado} es el original y no hay alertas ni advertencias.
 */
public record Registro(
        EventoRegistrado registrado, boolean duplicado, List<Alerta> alertas, List<String> advertencias) {

    public Registro {
        alertas = List.copyOf(alertas);
        advertencias = List.copyOf(advertencias);
    }

    public Registro(EventoRegistrado registrado, boolean duplicado, List<Alerta> alertas) {
        this(registrado, duplicado, alertas, List.of());
    }
}
