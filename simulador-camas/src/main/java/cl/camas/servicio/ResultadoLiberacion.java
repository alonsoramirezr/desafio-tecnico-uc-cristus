package cl.camas.servicio;

/** El resultado de liberar una clave. El box es el que se liberó, o {@code null} si la clave no tenía uno. */
public record ResultadoLiberacion(boolean falla, String box) {

    public static ResultadoLiberacion liberado(String box) {
        return new ResultadoLiberacion(false, box);
    }

    public static ResultadoLiberacion fallida() {
        return new ResultadoLiberacion(true, null);
    }
}
