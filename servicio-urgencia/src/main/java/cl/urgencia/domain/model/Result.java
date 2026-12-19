package cl.urgencia.domain.model;

/** Resultado de una operación que puede rechazarse. Un rechazo es esperable, por eso no es una excepción. */
public sealed interface Result<T> permits Result.Success, Result.Failure {

    record Success<T>(T value) implements Result<T> {}

    record Failure<T>(String errorMessage, String errorCode) implements Result<T> {}

    static <T> Result<T> ok(T value) {
        return new Success<>(value);
    }

    static <T> Result<T> fail(String message, String code) {
        return new Failure<>(message, code);
    }
}
