package cl.urgencia.domain.ports.in;

public interface ProcesadorUseCase {

    /** Hace el siguiente trabajo con camas, si hay uno. Devuelve si hizo algo, para seguir de inmediato. */
    boolean procesarSiguiente();
}
