package cl.camas.servicio;

/** Un paso de la secuencia fija que las pruebas indican al iniciar (D49). */
public enum PasoSecuencia {
    /** Responde de inmediato. */
    EXITO,
    /** Responde 503 de inmediato. */
    FALLA,
    /** Demora el máximo y responde. */
    LENTA
}
