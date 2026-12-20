package cl.camas.servicio;

/** Un box entregado a una persona con su clave. */
public record Asignacion(String clave, String pacienteId, String box) {}
