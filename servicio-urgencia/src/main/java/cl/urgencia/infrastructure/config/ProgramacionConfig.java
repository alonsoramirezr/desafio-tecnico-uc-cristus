package cl.urgencia.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas: la revisión periódica y los avisos en vivo. */
@Configuration
@EnableScheduling
public class ProgramacionConfig {}
