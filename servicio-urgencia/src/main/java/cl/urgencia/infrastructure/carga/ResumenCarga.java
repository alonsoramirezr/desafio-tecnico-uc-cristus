package cl.urgencia.infrastructure.carga;

import java.util.List;

/** Cuántos eventos aceptó, ignoró por repetidos y rechazó el servicio, y por qué rechazó cada uno. */
public record ResumenCarga(int aceptados, int duplicados, List<String> rechazados, List<String> otros) {

    public ResumenCarga {
        rechazados = List.copyOf(rechazados);
        otros = List.copyOf(otros);
    }

    public int enviados() {
        return aceptados + duplicados + rechazados.size() + otros.size();
    }

    public String texto() {
        StringBuilder texto = new StringBuilder()
                .append("Eventos enviados: ")
                .append(enviados())
                .append('\n')
                .append("  Aceptados:  ")
                .append(aceptados)
                .append('\n')
                .append("  Duplicados: ")
                .append(duplicados)
                .append('\n')
                .append("  Rechazados: ")
                .append(rechazados.size())
                .append('\n');
        rechazados.forEach(rechazado -> texto.append("    ").append(rechazado).append('\n'));
        if (!otros.isEmpty()) {
            texto.append("  Sin procesar: ").append(otros.size()).append('\n');
            otros.forEach(otro -> texto.append("    ").append(otro).append('\n'));
        }
        return texto.toString();
    }
}
