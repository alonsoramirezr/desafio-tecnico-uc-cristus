package cl.urgencia.domain.ports.out;

import java.time.Instant;
import java.util.Optional;

/** La hora con que se miden las esperas (plan.md, «Dos relojes», y D39). */
public interface RelojUrgenciaPort {

    /** El instante en que se evalúa la urgencia, o vacío si el reloj avanza con los eventos y todavía no hay. */
    Optional<Instant> ahora();

    /** La hora más tardía que puede tener un evento nuevo, o vacío si todavía no hay con qué comparar (D38). */
    Optional<Instant> horaMaximaDeEvento();
}
