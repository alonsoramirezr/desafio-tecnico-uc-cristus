package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.Result;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAccessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Convierte en un instante una hora escrita como texto, con zona o sin ella (D24 y D30). */
@Component
public class FechaHoraParser {

    private final ZoneId zonaHoraria;

    public FechaHoraParser(@Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.zonaHoraria = zonaHoraria;
    }

    public Result<Instant> parse(String texto) {
        try {
            TemporalAccessor hora =
                    DateTimeFormatter.ISO_DATE_TIME.parseBest(texto, OffsetDateTime::from, LocalDateTime::from);
            if (hora instanceof OffsetDateTime conZona) {
                return Result.ok(conZona.toInstant());
            }
            return parseSinZona(LocalDateTime.from(hora));
        } catch (DateTimeParseException e) {
            return Result.fail("la fecha y hora no es válida", "FECHA_HORA_INVALIDA");
        }
    }

    /**
     * Si la hora ocurrió dos veces por el cambio de hora, atZone elige la primera. Si no existió, la corre a la hora
     * válida siguiente (D30).
     */
    private Result<Instant> parseSinZona(LocalDateTime hora) {
        return Result.ok(hora.atZone(zonaHoraria).toInstant());
    }
}
