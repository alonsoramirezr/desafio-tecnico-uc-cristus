package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.infrastructure.persistence.entities.AlertaEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AlertaJpaRepository extends JpaRepository<AlertaEntity, Long> {

    List<AlertaEntity> findAllByOrderById();

    Optional<AlertaEntity> findFirstByTipoOrderByIdDesc(TipoAlerta tipo);

    @Query("select a.pacienteId from AlertaEntity a where a.tipo = :tipo and a.pacienteId is not null")
    List<String> findPacienteIdByTipo(TipoAlerta tipo);
}
