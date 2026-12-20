package cl.camas.servicio;

import java.time.Duration;

/** Cómo responderá una llamada: cuánto demora y si falla con 503. */
public record Llamada(Duration demora, boolean falla) {}
