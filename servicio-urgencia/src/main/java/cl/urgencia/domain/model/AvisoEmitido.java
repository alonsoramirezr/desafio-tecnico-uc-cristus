package cl.urgencia.domain.model;

/** Un aviso ya guardado. Su número correlativo permite retomar una conexión donde quedó (G3 y D44). */
public record AvisoEmitido(long id, Aviso aviso) {}
