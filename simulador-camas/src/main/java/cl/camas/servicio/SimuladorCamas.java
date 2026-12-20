package cl.camas.servicio;

import cl.camas.archivo.AlmacenDeCamas;
import cl.camas.archivo.EstadoGuardado;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * El sistema de camas simulado (FR23 y FR25). Decide la respuesta antes de esperar: una falla no asigna nada, y un
 * éxito deja el box asignado y guardado antes de la demora, aunque el cliente ya no espere (D22). La demora ocurre fuera
 * del bloqueo, así una llamada lenta no detiene a las demás.
 */
public class SimuladorCamas {

    private static final String PREFIJO_BOX = "BOX-";

    private final AlmacenDeCamas almacen;
    private final Azar azar;
    private final Espera espera;
    private final int boxes;
    private final Map<String, Asignacion> asignacionesPorClave = new LinkedHashMap<>();
    private final Set<String> clavesLiberadas = new HashSet<>();

    public SimuladorCamas(AlmacenDeCamas almacen, Azar azar, Espera espera, int boxes) {
        this.almacen = almacen;
        this.azar = azar;
        this.espera = espera;
        this.boxes = boxes;
        EstadoGuardado guardado = almacen.cargar();
        for (Asignacion asignacion : guardado.asignaciones()) {
            asignacionesPorClave.put(asignacion.clave(), asignacion);
        }
        clavesLiberadas.addAll(guardado.clavesLiberadas());
    }

    public ResultadoAsignacion asignar(String pacienteId, String clave) {
        Llamada llamada = azar.siguiente();
        ResultadoAsignacion resultado =
                llamada.falla() ? ResultadoAsignacion.de(TipoAsignacion.FALLA) : asignarAhora(pacienteId, clave);
        espera.esperar(llamada.demora());
        return resultado;
    }

    /** Anula la clave aunque nunca se haya usado, para que una asignación atrasada no entregue un box (D50). */
    public ResultadoLiberacion liberar(String clave) {
        Llamada llamada = azar.siguiente();
        ResultadoLiberacion resultado = llamada.falla() ? ResultadoLiberacion.fallida() : liberarAhora(clave);
        espera.esperar(llamada.demora());
        return resultado;
    }

    /** Las asignaciones vigentes, en el orden en que se hicieron. */
    public synchronized List<Asignacion> estado() {
        return List.copyOf(asignacionesPorClave.values());
    }

    public synchronized int libres() {
        return boxes - asignacionesPorClave.size();
    }

    private synchronized ResultadoAsignacion asignarAhora(String pacienteId, String clave) {
        if (clavesLiberadas.contains(clave)) {
            return ResultadoAsignacion.de(TipoAsignacion.CLAVE_LIBERADA);
        }
        Asignacion existente = asignacionesPorClave.get(clave);
        if (existente != null) {
            return existente.pacienteId().equals(pacienteId)
                    ? ResultadoAsignacion.asignado(existente.box())
                    : ResultadoAsignacion.de(TipoAsignacion.CLAVE_DE_OTRA_PERSONA);
        }
        Optional<String> libre = boxLibreDeMenorNumero();
        if (libre.isEmpty()) {
            return ResultadoAsignacion.de(TipoAsignacion.SIN_BOXES);
        }
        asignacionesPorClave.put(clave, new Asignacion(clave, pacienteId, libre.get()));
        guardar();
        return ResultadoAsignacion.asignado(libre.get());
    }

    private synchronized ResultadoLiberacion liberarAhora(String clave) {
        Asignacion liberada = asignacionesPorClave.remove(clave);
        boolean anulada = clavesLiberadas.add(clave);
        if (liberada != null || anulada) {
            guardar();
        }
        return ResultadoLiberacion.liberado(liberada == null ? null : liberada.box());
    }

    private Optional<String> boxLibreDeMenorNumero() {
        Set<String> ocupados = new HashSet<>();
        for (Asignacion asignacion : asignacionesPorClave.values()) {
            ocupados.add(asignacion.box());
        }
        for (int numero = 1; numero <= boxes; numero++) {
            String box = PREFIJO_BOX + numero;
            if (!ocupados.contains(box)) {
                return Optional.of(box);
            }
        }
        return Optional.empty();
    }

    private void guardar() {
        almacen.guardar(
                new EstadoGuardado(new ArrayList<>(asignacionesPorClave.values()), List.copyOf(clavesLiberadas)));
    }
}
