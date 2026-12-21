package cl.urgencia.domain;

import cl.urgencia.RelojAjustable;
import cl.urgencia.domain.model.RespuestaCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.ports.out.CamasPort;
import cl.urgencia.domain.ports.out.EstadoDeCamas;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Camas en memoria, con las reglas del simulador: misma clave, mismo box; el de menor número; una clave liberada queda
 * anulada (D18, D22, D50 y D51). Se puede programar la respuesta de las próximas llamadas o dejarlo caído.
 *
 * <p>Una respuesta {@code DEMORA} sí asigna el box, como el simulador cuando demora: la respuesta se pierde, pero el box
 * queda asignado (FR23). Avanza el reloj el tiempo máximo.
 */
public class CamasFalso implements CamasPort {

    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(3);

    private final int boxes;
    private final RelojAjustable reloj;
    private final Map<String, String> boxPorClave = new LinkedHashMap<>();
    private final Set<String> anuladas = new HashSet<>();
    private final Deque<ResultadoCamas> programadas = new ArrayDeque<>();
    private final List<String> llamadas = new ArrayList<>();
    private boolean caido;
    private Runnable despuesDeLlamar = () -> {};

    public CamasFalso(int boxes, RelojAjustable reloj) {
        this.boxes = boxes;
        this.reloj = reloj;
    }

    public void programar(ResultadoCamas... resultados) {
        programadas.addAll(List.of(resultados));
    }

    public void caer() {
        caido = true;
    }

    public void levantar() {
        caido = false;
    }

    /** Se ejecuta después de cada llamada, como un evento que llega mientras se espera la respuesta. */
    public void despuesDeLlamar(Runnable accion) {
        this.despuesDeLlamar = accion;
    }

    /** Cada llamada como "operacion clave", en orden. */
    public List<String> llamadas() {
        return List.copyOf(llamadas);
    }

    public Map<String, String> boxPorClave() {
        return Map.copyOf(boxPorClave);
    }

    public Set<String> anuladas() {
        return Set.copyOf(anuladas);
    }

    @Override
    public RespuestaCamas asignar(String pacienteId, String clave) {
        llamadas.add("asignar " + clave);
        try {
            ResultadoCamas forzado = siguienteForzado();
            if (forzado == ResultadoCamas.FALLA
                    || forzado == ResultadoCamas.SIN_CONEXION
                    || forzado == ResultadoCamas.INESPERADA) {
                return RespuestaCamas.de(forzado);
            }
            RespuestaCamas real = asignarDeVerdad(clave);
            if (forzado == ResultadoCamas.DEMORA) {
                reloj.avanzar(TIEMPO_MAXIMO);
                return RespuestaCamas.de(ResultadoCamas.DEMORA);
            }
            return real;
        } finally {
            despuesDeLlamar.run();
        }
    }

    @Override
    public RespuestaCamas liberar(String clave) {
        llamadas.add("liberar " + clave);
        ResultadoCamas forzado = siguienteForzado();
        if (forzado != null) {
            return RespuestaCamas.de(forzado);
        }
        anuladas.add(clave);
        return new RespuestaCamas(ResultadoCamas.LIBERADO, boxPorClave.remove(clave));
    }

    @Override
    public EstadoDeCamas consultarEstado() {
        llamadas.add("estado");
        ResultadoCamas forzado = siguienteForzado();
        if (forzado != null) {
            return new EstadoDeCamas(forzado, Map.of());
        }
        return new EstadoDeCamas(ResultadoCamas.CONSULTADO, boxPorClave);
    }

    private ResultadoCamas siguienteForzado() {
        if (!programadas.isEmpty()) {
            return programadas.poll();
        }
        return caido ? ResultadoCamas.FALLA : null;
    }

    private RespuestaCamas asignarDeVerdad(String clave) {
        if (anuladas.contains(clave)) {
            return RespuestaCamas.de(ResultadoCamas.CLAVE_LIBERADA);
        }
        if (boxPorClave.containsKey(clave)) {
            return new RespuestaCamas(ResultadoCamas.ASIGNADO, boxPorClave.get(clave));
        }
        for (int numero = 1; numero <= boxes; numero++) {
            String box = "BOX-" + numero;
            if (!boxPorClave.containsValue(box)) {
                boxPorClave.put(clave, box);
                return new RespuestaCamas(ResultadoCamas.ASIGNADO, box);
            }
        }
        return RespuestaCamas.de(ResultadoCamas.SIN_BOXES);
    }
}
