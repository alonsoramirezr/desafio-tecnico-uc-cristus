package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.EventoRegistrado;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.ZoneId;
import java.util.List;

public record RechazosResponse(@JsonProperty("rechazos") List<RechazoResponse> rechazos) {

    public static RechazosResponse from(List<EventoRegistrado> rechazados, ZoneId zonaHoraria) {
        return new RechazosResponse(rechazados.stream()
                .map(rechazado -> RechazoResponse.from(rechazado, zonaHoraria))
                .toList());
    }
}
