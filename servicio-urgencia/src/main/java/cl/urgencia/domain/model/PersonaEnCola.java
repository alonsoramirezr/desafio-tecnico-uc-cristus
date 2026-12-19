package cl.urgencia.domain.model;

import java.time.Duration;
import java.time.Instant;

/** Una persona en espera, vista en un instante: cuánto lleva y si excedió su objetivo (FR7 y FR9). */
public record PersonaEnCola(Persona persona, long esperaMin, boolean excedioObjetivo) {

    public static PersonaEnCola en(Instant instante, Persona persona, TiemposObjetivo tiemposObjetivo) {
        // Se compara en minutos completos, igual que como se muestra (D29).
        long esperaMin = Duration.between(persona.horaTriage(), instante).toMinutes();
        long objetivoMin = tiemposObjetivo.de(persona.categoria()).toMinutes();
        return new PersonaEnCola(persona, esperaMin, esperaMin > objetivoMin);
    }
}
