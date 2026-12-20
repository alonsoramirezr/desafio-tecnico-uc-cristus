package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import cl.urgencia.infrastructure.web.dto.EventoResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.databind.exc.MismatchedInputException;

/** Responde los errores que ocurren fuera de los controladores, sin detalles internos (FR37). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final EventoUseCase eventoUseCase;

    public GlobalExceptionHandler(EventoUseCase eventoUseCase) {
        this.eventoUseCase = eventoUseCase;
    }

    /** El cuerpo no es JSON (400), o lo es pero un valor es de otro tipo (422). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleNoSePuedeLeer(HttpMessageNotReadableException e) {
        if (e.getCause() instanceof MismatchedInputException || e.getCause() instanceof InputCoercionException) {
            return rechazado(motivoDeOtroTipo((JacksonException) e.getCause()), "TIPO_DE_DATO_INVALIDO");
        }
        return error(HttpStatus.BAD_REQUEST, "el cuerpo debe ser un JSON", "JSON_INVALIDO");
    }

    @ExceptionHandler(PeticionDemasiadoGrandeException.class)
    public ResponseEntity<ErrorResponse> handleDemasiadoGrande(PeticionDemasiadoGrandeException e) {
        return error(HttpStatus.CONTENT_TOO_LARGE, e.getMessage(), "PETICION_DEMASIADO_GRANDE");
    }

    /** El cliente cerró la conexión, por ejemplo la de avisos en vivo: es normal y no hay a quién responder. */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClienteDesconectado() {
        log.debug("resultado=CLIENTE_DESCONECTADO");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleInesperado(Exception e) {
        // Errores propios de HTTP, como una ruta inexistente: conservan su código.
        if (e instanceof org.springframework.web.ErrorResponse errorDeSpring) {
            return error(errorDeSpring.getStatusCode(), "la petición no es válida", "PETICION_INVALIDA");
        }
        log.error("resultado=ERROR codigo=ERROR_INTERNO", e);
        return ResponseEntity.internalServerError()
                .body(new ErrorResponse("ocurrió un error interno", "ERROR_INTERNO"));
    }

    private static String motivoDeOtroTipo(JacksonException e) {
        return e.getPath().isEmpty()
                ? "el evento debe ser un objeto JSON"
                : e.getPath().getFirst().getPropertyName() + " tiene un valor de otro tipo";
    }

    /** El JSON no se alcanzó a convertir, así que solo se conoce el motivo. */
    private ResponseEntity<EventoResponse> rechazado(String motivo, String codigo) {
        EventoRecibido sinDatos = new EventoRecibido(null, null, null, null, null, null);
        Registro registro = eventoUseCase.rechazar(sinDatos, motivo, codigo);
        log.warn("resultado=RECHAZADO codigo={}", codigo);
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(EventoResponse.from(registro));
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatusCode status, String motivo, String codigo) {
        log.warn("resultado=ERROR codigo={} http={}", codigo, status.value());
        return ResponseEntity.status(status).body(new ErrorResponse(motivo, codigo));
    }
}
