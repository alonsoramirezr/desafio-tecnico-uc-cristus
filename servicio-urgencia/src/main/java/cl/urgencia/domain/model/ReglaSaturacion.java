package cl.urgencia.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Cuándo hay demasiadas personas en espera en C3, y cuánto se espera antes de volver a avisar (FR21 y FR22). */
public record ReglaSaturacion(int personas, Duration pausa) {

    public ReglaSaturacion {
        if (personas < 1) {
            throw new IllegalArgumentException("La saturación necesita al menos 1 persona");
        }
        if (pausa == null || pausa.isNegative()) {
            throw new IllegalArgumentException("Pausa de saturación ausente o negativa");
        }
    }

    public Optional<Alerta> evaluar(Cola cola, Optional<Alerta> ultimaAlerta) {
        // Cuenta la categoría efectiva: una C4 que subió suma, y una C3 que pasó a C2 no.
        List<String> enC3 = cola.personas().stream()
                .filter(enCola -> enCola.categoriaEfectiva() == Categoria.C3)
                .map(enCola -> enCola.persona().pacienteId())
                .toList();
        if (enC3.size() < personas || estaEnPausa(ultimaAlerta, cola.instante())) {
            return Optional.empty();
        }
        return Optional.of(Alerta.saturacion(cola.instante(), enC3));
    }

    private boolean estaEnPausa(Optional<Alerta> ultimaAlerta, Instant ahora) {
        return ultimaAlerta
                .map(alerta -> ahora.isBefore(alerta.hora().plus(pausa)))
                .orElse(false);
    }
}
