package cl.urgencia.domain.model;

import java.util.List;

/**
 * Lo que resultó de recibir un evento, con las alertas que emitió. Si es un duplicado, {@code registrado} es el original
 * y no hay alertas.
 */
public record Registro(EventoRegistrado registrado, boolean duplicado, List<Alerta> alertas) {}
