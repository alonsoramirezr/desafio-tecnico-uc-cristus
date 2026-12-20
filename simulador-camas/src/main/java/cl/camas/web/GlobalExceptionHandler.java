package cl.camas.web;

import cl.camas.web.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Responde los errores sin detalles internos (plan.md, H3). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleDatoInvalido(MethodArgumentNotValidException e) {
        String motivo = e.getBindingResult().getFieldErrors().getFirst().getDefaultMessage();
        return error(HttpStatusCode.valueOf(400), motivo, "DATO_INVALIDO");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNoSePuedeLeer(HttpMessageNotReadableException e) {
        return error(HttpStatusCode.valueOf(400), "el cuerpo debe ser un JSON válido", "JSON_INVALIDO");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleInesperado(Exception e) {
        if (e instanceof org.springframework.web.ErrorResponse errorDeSpring) {
            return error(errorDeSpring.getStatusCode(), "la petición no es válida", "PETICION_INVALIDA");
        }
        log.error("resultado=ERROR codigo=ERROR_INTERNO", e);
        return ResponseEntity.internalServerError()
                .body(new ErrorResponse("ocurrió un error interno", "ERROR_INTERNO"));
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatusCode status, String motivo, String codigo) {
        log.warn("resultado=ERROR codigo={} http={}", codigo, status.value());
        return ResponseEntity.status(status).body(new ErrorResponse(motivo, codigo));
    }
}
