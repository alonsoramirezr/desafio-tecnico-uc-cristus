package cl.urgencia.domain.model;

/** Una respuesta de camas: el resultado y, si lo hay, el box asignado o liberado. */
public record RespuestaCamas(ResultadoCamas resultado, String box) {

    public static RespuestaCamas de(ResultadoCamas resultado) {
        return new RespuestaCamas(resultado, null);
    }
}
