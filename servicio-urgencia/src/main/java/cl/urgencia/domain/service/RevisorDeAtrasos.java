package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Escalamiento;
import cl.urgencia.domain.model.PersonaEnCola;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Detecta en la cola a quien excedió su objetivo o escaló, y lo deja registrado una sola vez por persona (FR12, FR26 y
 * D8). Lo usan el procesamiento de eventos y la revisión periódica.
 */
public class RevisorDeAtrasos {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TiemposObjetivo tiemposObjetivo;

    public RevisorDeAtrasos(UrgenciaRepositoryPort urgenciaRepositoryPort, TiemposObjetivo tiemposObjetivo) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.tiemposObjetivo = tiemposObjetivo;
    }

    /** Devuelve las alertas de tiempo excedido nuevas, en el orden de la cola. */
    public List<Alerta> revisar(Cola cola) {
        Set<String> conAlerta = urgenciaRepositoryPort.findPacientesConAlerta(TipoAlerta.TIEMPO_EXCEDIDO);
        Set<String> escalados = urgenciaRepositoryPort.findPacientesEscalados();
        List<Alerta> nuevas = new ArrayList<>();
        for (PersonaEnCola enCola : cola.personas()) {
            String pacienteId = enCola.persona().pacienteId();
            if (enCola.excedioObjetivo() && !conAlerta.contains(pacienteId)) {
                nuevas.add(avisarTiempoExcedido(cola, enCola));
            }
            if (enCola.escalamiento().isPresent() && !escalados.contains(pacienteId)) {
                registrarEscalamiento(cola, enCola, enCola.escalamiento().get());
            }
        }
        return nuevas;
    }

    private Alerta avisarTiempoExcedido(Cola cola, PersonaEnCola enCola) {
        long objetivoMin = tiemposObjetivo.de(enCola.persona().categoria()).toMinutes();
        Alerta alerta = Alerta.tiempoExcedido(cola.instante(), enCola, objetivoMin);
        urgenciaRepositoryPort.saveAlerta(alerta);
        urgenciaRepositoryPort.saveAviso(Aviso.de(alerta));
        urgenciaRepositoryPort.saveHistorial(new EntradaHistorial(
                enCola.persona().pacienteId(), cola.instante(), TipoEntrada.ALERTA, alerta.detalle(), null));
        return alerta;
    }

    private void registrarEscalamiento(Cola cola, PersonaEnCola enCola, Escalamiento escalamiento) {
        urgenciaRepositoryPort.saveHistorial(new EntradaHistorial(
                enCola.persona().pacienteId(), cola.instante(), TipoEntrada.ESCALAMIENTO, escalamiento.motivo(), null));
    }
}
