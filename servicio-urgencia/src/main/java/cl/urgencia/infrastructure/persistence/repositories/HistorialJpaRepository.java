package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.infrastructure.persistence.entities.HistorialEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HistorialJpaRepository extends JpaRepository<HistorialEntity, Long> {

    List<HistorialEntity> findByPacienteIdOrderById(String pacienteId);

    @Query("select h.pacienteId from HistorialEntity h where h.tipo = :tipo")
    List<String> findPacienteIdByTipo(TipoEntrada tipo);
}
