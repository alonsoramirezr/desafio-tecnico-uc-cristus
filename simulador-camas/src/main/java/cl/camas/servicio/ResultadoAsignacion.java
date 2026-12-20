package cl.camas.servicio;

/** El resultado de pedir un box. El box solo viene cuando se asignó. */
public record ResultadoAsignacion(TipoAsignacion tipo, String box) {

    public static ResultadoAsignacion asignado(String box) {
        return new ResultadoAsignacion(TipoAsignacion.ASIGNADO, box);
    }

    public static ResultadoAsignacion de(TipoAsignacion tipo) {
        return new ResultadoAsignacion(tipo, null);
    }
}
