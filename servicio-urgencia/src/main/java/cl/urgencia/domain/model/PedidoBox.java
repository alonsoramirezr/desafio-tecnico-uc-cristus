package cl.urgencia.domain.model;

/** El resultado de pedir box (FR35 y D21). */
public sealed interface PedidoBox {

    /** Se creó la solicitud: 202. */
    record Creada(SolicitudBox solicitud) implements PedidoBox {}

    /** La persona ya tenía solicitud: se devuelve la misma, 200. */
    record Existente(SolicitudBox solicitud) implements PedidoBox {}

    /** No es la siguiente: 409, con quién sigue, o {@code null} si no queda nadie sin solicitud. */
    record NoEsLaSiguiente(String siguiente) implements PedidoBox {}

    record Invalido(String motivo, String codigo) implements PedidoBox {}
}
