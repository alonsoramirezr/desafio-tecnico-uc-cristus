package cl.urgencia.domain.model;

/** Lo que resultó de recibir un evento. Si es un duplicado, {@code registrado} es el original. */
public record Registro(EventoRegistrado registrado, boolean duplicado) {}
