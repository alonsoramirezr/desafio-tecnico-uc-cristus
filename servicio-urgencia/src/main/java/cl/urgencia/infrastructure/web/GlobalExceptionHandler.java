package cl.urgencia.infrastructure.web;

import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import cl.urgencia.infrastructure.web.dto.EventoRequest;
import cl.urgencia.infrastructure.web.dto.EventoResponse;
import java.util.Comparator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.databind.exc.MismatchedInputException;

/** Responde los errores que ocurren fuera de los controladores, sin detalles internos (FR37). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Un dato falta o no cumple las anotaciones de {@link EventoRequest}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<EventoResponse> handleDatoInvalido(MethodArgumentNotValidException e) {
        FieldError error = e.getFieldErrors().stream()
                .min(Comparator.comparing(FieldError::getField))
                .orElseThrow();
        // Un event_id inválido no se repite en la respuesta ni en el log.
        String eventId = e.getTarget() instanceof EventoRequest request
                        && !e.getBindingResult().hasFieldErrors("eventId")
                ? request.eventId()
                : null;
        return rechazado(eventId, error.getDefaultMessage(), "DATO_INVALIDO");
    }

    /** El cuerpo no es JSON (400), o lo es pero un valor es de otro tipo (422). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleNoSePuedeLeer(HttpMessageNotReadableException e) {
        if (e.getCause() instanceof MismatchedInputException || e.getCause() instanceof InputCoercionException) {
            return rechazado(null, motivoDeOtroTipo((JacksonException) e.getCause()), "TIPO_DE_DATO_INVALIDO");
        }
        return error(HttpStatus.BAD_REQUEST, "el cuerpo debe ser un JSON", "JSON_INVALIDO");
    }

    @ExceptionHandler(PeticionDemasiadoGrandeException.class)
    public ResponseEntity<ErrorResponse> handleDemasiadoGrande(PeticionDemasiadoGrandeException e) {
        return error(HttpStatus.CONTENT_TOO_LARGE, e.getMessage(), "PETICION_DEMASIADO_GRANDE");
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

    private static ResponseEntity<EventoResponse> rechazado(String eventId, String motivo, String codigo) {
        log.warn("evento={} resultado=RECHAZADO codigo={}", eventId, codigo);
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(EventoResponse.rechazado(eventId, motivo, codigo));
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatusCode status, String motivo, String codigo) {
        log.warn("resultado=ERROR codigo={} http={}", codigo, status.value());
        return ResponseEntity.status(status).body(new ErrorResponse(motivo, codigo));
    }
}
