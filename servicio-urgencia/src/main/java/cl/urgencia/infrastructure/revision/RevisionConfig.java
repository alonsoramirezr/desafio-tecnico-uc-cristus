package cl.urgencia.infrastructure.revision;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Se puede apagar para que las pruebas decidan cuándo revisar. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "urgencia.revision.activa", havingValue = "true", matchIfMissing = true)
public class RevisionConfig {}
