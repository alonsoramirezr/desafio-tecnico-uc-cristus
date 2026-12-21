package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EstadoCamas;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.infrastructure.persistence.entities.AlertaEntity;
import cl.urgencia.infrastructure.persistence.entities.AvisoEntity;
import cl.urgencia.infrastructure.persistence.entities.ControlEntity;
import cl.urgencia.infrastructure.persistence.entities.EventoEntity;
import cl.urgencia.infrastructure.persistence.entities.HistorialEntity;
import cl.urgencia.infrastructure.persistence.entities.IntentoCamasEntity;
import cl.urgencia.infrastructure.persistence.entities.PersonaEntity;
import cl.urgencia.infrastructure.persistence.entities.SolicitudBoxEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

/** El estado en PostgreSQL. Las transacciones las abre quien llama a los casos de uso (BeanConfig). */
@Repository
public class PostgresUrgenciaRepository implements UrgenciaRepositoryPort {

    private final EventoJpaRepository eventos;
    private final PersonaJpaRepository personas;
    private final AlertaJpaRepository alertas;
    private final AvisoJpaRepository avisos;
    private final HistorialJpaRepository historial;
    private final ControlJpaRepository control;
    private final SolicitudBoxJpaRepository solicitudes;
    private final IntentoCamasJpaRepository intentos;

    public PostgresUrgenciaRepository(
            EventoJpaRepository eventos,
            PersonaJpaRepository personas,
            AlertaJpaRepository alertas,
            AvisoJpaRepository avisos,
            HistorialJpaRepository historial,
            ControlJpaRepository control,
            SolicitudBoxJpaRepository solicitudes,
            IntentoCamasJpaRepository intentos) {
        this.eventos = eventos;
        this.personas = personas;
        this.alertas = alertas;
        this.avisos = avisos;
        this.historial = historial;
        this.control = control;
        this.solicitudes = solicitudes;
        this.intentos = intentos;
    }

    @Override
    public void bloquearProcesamiento() {
        control.bloquear(ControlEntity.ID).orElseThrow();
    }

    @Override
    public Optional<Persona> findPersona(String pacienteId) {
        return personas.findById(pacienteId).map(PersonaEntity::toDomain);
    }

    @Override
    public List<Persona> findEnEspera() {
        return personas.findByEstado(Estado.EN_ESPERA).stream()
                .map(PersonaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<Persona> findEnAtencionConBox(String box) {
        return personas.findFirstByEstadoAndBox(Estado.EN_ATENCION, box).map(PersonaEntity::toDomain);
    }

    @Override
    public void save(Persona persona) {
        personas.save(PersonaEntity.from(persona));
    }

    @Override
    public List<EventoRegistrado> findEventos(String eventId) {
        return eventos.findByEventIdOrderByOrden(eventId).stream()
                .map(EventoEntity::toDomain)
                .toList();
    }

    @Override
    public List<EventoRegistrado> findRechazados() {
        return eventos.findByCodigoIsNotNullOrderByOrden().stream()
                .map(EventoEntity::toDomain)
                .toList();
    }

    @Override
    public void saveEvento(EventoRegistrado evento) {
        eventos.save(EventoEntity.from(evento));
    }

    @Override
    public Optional<Instant> findUltimaHora() {
        return control.findById(ControlEntity.ID).map(ControlEntity::getUltimaHora);
    }

    @Override
    public void saveUltimaHora(Instant ultimaHora) {
        ControlEntity fila = control.findById(ControlEntity.ID).orElseThrow();
        fila.setUltimaHora(ultimaHora);
        control.save(fila);
    }

    @Override
    public void saveAlerta(Alerta alerta) {
        alertas.save(AlertaEntity.from(alerta));
    }

    @Override
    public List<Alerta> findAlertas() {
        return alertas.findAllByOrderById().stream().map(AlertaEntity::toDomain).toList();
    }

    @Override
    public Optional<Alerta> findUltimaAlerta(TipoAlerta tipo) {
        return alertas.findFirstByTipoOrderByIdDesc(tipo).map(AlertaEntity::toDomain);
    }

    @Override
    public Set<String> findPacientesConAlerta(TipoAlerta tipo) {
        return Set.copyOf(alertas.findPacienteIdByTipo(tipo));
    }

    @Override
    public void saveAviso(Aviso aviso) {
        avisos.save(AvisoEntity.from(aviso));
    }

    @Override
    public List<AvisoEmitido> findAvisosDespuesDe(long id) {
        return avisos.findByIdGreaterThanOrderById(id).stream()
                .map(AvisoEntity::toDomain)
                .toList();
    }

    @Override
    public long findUltimoAvisoId() {
        return avisos.findUltimoId();
    }

    @Override
    public void saveHistorial(EntradaHistorial entrada) {
        historial.save(HistorialEntity.from(entrada));
    }

    @Override
    public List<EntradaHistorial> findHistorial(String pacienteId) {
        return historial.findByPacienteIdOrderById(pacienteId).stream()
                .map(HistorialEntity::toDomain)
                .toList();
    }

    @Override
    public Set<String> findPacientesEscalados() {
        return historial.findPacienteIdByTipo(TipoEntrada.ESCALAMIENTO).stream().collect(Collectors.toSet());
    }

    @Override
    public long nextOrdenTriage() {
        return control.nextOrdenTriage();
    }

    @Override
    public Optional<SolicitudBox> findSolicitud(String pacienteId) {
        return solicitudes.findById(pacienteId).map(SolicitudBoxEntity::toDomain);
    }

    @Override
    public List<SolicitudBox> findSolicitudes() {
        return solicitudes.findAllByOrderByOrden().stream()
                .map(SolicitudBoxEntity::toDomain)
                .toList();
    }

    /** Actualiza la fila existente para conservar el orden que asignó la base. */
    @Override
    public void saveSolicitud(SolicitudBox solicitud) {
        Optional<SolicitudBoxEntity> existente = solicitudes.findById(solicitud.pacienteId());
        if (existente.isPresent()) {
            existente.get().actualizar(solicitud);
            solicitudes.saveAndFlush(existente.get());
        } else {
            solicitudes.saveAndFlush(SolicitudBoxEntity.from(solicitud));
        }
    }

    @Override
    public EstadoCamas findEstadoCamas(Duration pausaInicial) {
        ControlEntity fila = control.findById(ControlEntity.ID).orElseThrow();
        Duration pausa = fila.getPausaCamasMs() == null ? pausaInicial : Duration.ofMillis(fila.getPausaCamasMs());
        return new EstadoCamas(pausa, fila.getProximoIntentoCamas(), fila.isCamasSinRespuesta());
    }

    @Override
    public void saveEstadoCamas(EstadoCamas estado) {
        ControlEntity fila = control.findById(ControlEntity.ID).orElseThrow();
        fila.setPausaCamasMs(estado.pausa().toMillis());
        fila.setProximoIntentoCamas(estado.proximoIntento());
        fila.setCamasSinRespuesta(estado.sinRespuesta());
        control.save(fila);
    }

    @Override
    public void saveIntento(IntentoCamas intento) {
        intentos.save(IntentoCamasEntity.from(intento));
    }

    @Override
    public List<IntentoCamas> findIntentos() {
        return intentos.findAllByOrderById().stream()
                .map(IntentoCamasEntity::toDomain)
                .toList();
    }
}
