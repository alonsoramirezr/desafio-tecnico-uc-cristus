# Urgencia: quién sigue y a quién se le pasó el tiempo — Plan técnico

> **Estado:** aprobado el 17-12-2026.
> Implementa los requisitos de [`spec.md`](spec.md). Los códigos FR, CA y D se definen allí.

## 1. Arquitectura

```mermaid
flowchart LR
  T[Sistema de triage] -->|eventos| A[API]
  J[Jefe de turno] -->|cola, alertas, pedir box| A
  subgraph Servicio de urgencia
    A --> M[Motor de reglas]
    M --> B[(PostgreSQL)]
    R[Revisión periódica] --> M
    P[Procesador de solicitudes de box] --> B
    P --> C[Conector de camas]
  end
  C -->|HTTP, máximo 3 s| S[Sistema de camas simulado]
```

Son dos programas en el mismo repositorio: el servicio de urgencia y el simulador de camas. Las reglas de negocio son Java puro, sin dependencias de la web, la base de datos ni la hora del sistema.

**Idea central:** recibir eventos y pedir boxes son procesos separados. Pedir un box solo deja una solicitud guardada; otro proceso llama al sistema de camas. Por eso una caída de camas no detiene la recepción de eventos ni la cola (FR19).

## 2. Tecnologías

| Elemento | Elección | Motivo |
|---|---|---|
| Lenguaje | Java 21 | Los tipos cerrados (`sealed`) y los `switch` exhaustivos obligan a tratar cada caso: cada tipo de evento, cada resultado y cada respuesta a un pedido de box. Los hilos virtuales que se mencionaban al planificar no se usaron en el programa: pedir box responde 202 sin esperar (D19) y camas se llama de a una (D20), así que nunca hay muchas esperas bloqueantes a la vez. Solo una prueba de avisos en vivo los usa (revisión del hito 6) |
| Framework | Spring Boot 4.2.0 | API, avisos en vivo, tareas periódicas y transacciones ya integradas |
| Base de datos | PostgreSQL | Transacciones y bloqueos que permiten más de una instancia |
| Acceso a datos | JPA, con SQL a mano en lo delicado | Menos código en lo simple, y lo que evita duplicados queda a la vista |
| Creación de tablas | Flyway | Las tablas quedan versionadas; JPA solo comprueba que coincidan |
| Construcción | Gradle con *wrapper* | No exige instalar Gradle; un comando construye y prueba ambos programas |
| Pruebas | JUnit 5, AssertJ y Testcontainers | Prueban contra un PostgreSQL real |
| Ejecución | Docker Compose | Un comando levanta la base y los dos programas |
| Integración continua | GitHub Actions | Ejecuta todas las pruebas en cada cambio |

Las demás versiones se fijan en la primera tarea.

## 3. Módulos

```text
servicio-urgencia/
  domain/
    model/        Conceptos y reglas puras: eventos, personas, cola, escalamiento, saturación
    ports/in/     Casos de uso que ofrece el dominio
    ports/out/    Lo que el dominio necesita: base de datos, camas y reloj
    service/      Implementación de los casos de uso, sin Spring
  infrastructure/
    web/          Endpoints HTTP, con sus DTO en web/dto
    persistence/  JPA, SQL a mano y migraciones
    camas/        Conector con tiempo máximo, reintentos y procesador de solicitudes
    carga/        Comando que envía eventos.jsonl a la API, con opción --hasta
    config/       Configuración de Spring y creación de los servicios
simulador-camas/  Programa independiente; solo se comunica por HTTP
05_urgencia/      Archivos entregados, sin modificar
```

## 4. Datos

| Tabla | Contenido | Garantía |
|---|---|---|
| `evento` | Número correlativo, `event_id`, contenido original, resultado y motivo | `event_id` único: un evento no se aplica dos veces (FR3). El correlativo da el orden de registro (D16) y permite guardar rechazos sin `event_id` |
| `persona` | Estado, categoría original, horas de cada etapa, box de atención | Una fila por persona |
| `solicitud_box` | Clave, situación, box, motivo y cantidad de intentos, fallas y demoras | Una solicitud por persona, y un box asignado a una sola persona (FR16) |
| `alerta` | Tipo, personas, hora y detalle | Una de tiempo excedido por persona (FR12). La última de saturación se obtiene de esta tabla |
| `historial` | Historial de cambios de cada persona, al que solo se agrega | FR26. Un solo escalamiento por persona (FR10) |
| `aviso` | Cada aviso en vivo: alertas y, en el hito 5, resultados de las solicitudes de box | Se escribe en la misma transacción que lo causa. Su correlativo permite retomar la conexión (G3, D42) |
| `control` | Última hora procesada, y pausa y próximo intento de camas (hito 5) | Fila única que ordena el procesamiento (FR21, FR22) y una pausa común a todas las personas pendientes (D-4) |

La **categoría efectiva no se guarda**: se calcula a partir de la original, la hora de triage y el instante de evaluación. Así es imposible escalar dos veces (FR10). Lo que se guarda es el registro de cuándo se detectó y por qué.

### Regla de acceso a datos

JPA por defecto. SQL a mano solo para insertar sin duplicar o reservar filas, **nunca para modificar datos que JPA ya leyó en la misma transacción**, porque JPA seguiría usando el valor antiguo. Las clases de JPA son distintas de las del dominio.

### Situaciones de una solicitud de box

```mermaid
stateDiagram-v2
  [*] --> Solicitando: jefe de turno pide box
  Solicitando --> Asignado: responde
  Solicitando --> Pendiente: se agotan los intentos o no hay boxes
  Pendiente --> Asignado: un reintento posterior responde
  Solicitando --> PorLiberar: la atención comienza antes
  Pendiente --> PorLiberar: la atención comienza antes
  Asignado --> PorLiberar: egreso, o atención en otro box
  PorLiberar --> Asignado: era el mismo box de la atención
  PorLiberar --> Cerrada: liberación confirmada
```

«Sin solicitar» es la ausencia de solicitud. `PorLiberar` y `Cerrada` son internas: ocurren cuando la persona ya salió de la cola.

## 5. API

Todas las rutas de esta tabla empiezan con `/api/v1` (J13).

| Operación | Uso | Respuesta |
|---|---|---|
| `POST /eventos` | Enviar un evento | 201 aceptado, 200 duplicado, 422 rechazado con motivo |
| `GET /cola?en=` | Ver la cola ahora o en un instante dado | Lista ordenada (FR9) |
| `POST /asignaciones` | Pedir box para una persona (`paciente_id`), que debe ser la siguiente | 202 aceptado, 200 si ya tenía solicitud, 409 si no es la siguiente, con quién sigue |
| `GET /asignaciones` | Ver solicitudes y personas pendientes | Lista |
| `GET /alertas` | Ver alertas, con filtro por tipo | Lista |
| `GET /avisos/en-vivo` | Recibir al instante cada alerta y el resultado de cada solicitud de box | Conexión abierta (Server-Sent Events) |
| `GET /rechazos` | Ver eventos rechazados y sus motivos | Lista |
| `GET /personas/{id}/registro` | Ver el historial de una persona | Lista |
| `GET /metricas` | Ver métricas (FR27), calculadas desde la base | Resumen en una respuesta |

«Emitir una alerta» significa guardarla, exponerla en la API, avisarla en vivo y escribirla en el log. No hay envío por correo ni mensajería. El aviso en vivo lee de la base los avisos nuevos cada segundo, así que funciona con varias copias del servicio y cada conexión retoma donde quedó (G3).

## 6. Cómo funcionan las partes críticas

### Procesar un evento

En una sola transacción: reservar la fila `control`, descartar si es duplicado, validar, aplicar, revisar atrasos y escalamientos, evaluar saturación y guardar el registro. Si algo falla, no queda nada a medias.

La misma revisión de atrasos y escalamientos corre además cada 30 segundos (D7).

El bloqueo procesa los eventos de a uno, también entre varias instancias. Es intencional: la saturación depende del orden, y unos 300 eventos en 12 horas están lejos de ser un límite.

### Pedir un box

1. `POST /asignaciones` comprueba que la persona indicada sea la siguiente, guarda la solicitud y responde de inmediato.
2. Un único procesador toma las solicitudes **en el orden vigente de la cola** y llama al sistema de camas. Si hay varias copias del servicio, se turnan mediante una reserva en la base. Nunca mantiene una transacción abierta durante la llamada.
3. Hace hasta 3 intentos de 3 segundos con la misma clave. Con pausas de 0,5 y 1 segundo entre ellos, el peor caso es de 10,5 segundos.
4. Si no hay respuesta, la persona queda pendiente y se emite una alerta.

Cada solicitud se reserva por un tiempo limitado. Si el servicio se reinicia a mitad de una llamada, la reserva vence y se retoma con la misma clave (D13).

### Recuperarse de una caída de dos horas

- Las personas pendientes comparten una sola pausa, que crece de 5 a 60 segundos. Tras cada pausa se prueba **solo con la primera de la cola**; si falla, no se insiste con las demás.
- Cuando camas responde, la pausa vuelve a 5 segundos y se sigue de inmediato con las siguientes, en orden.
- Una solicitud nueva adelanta la pasada, para que nadie con menor prioridad reciba box antes que una persona pendiente más urgente.
- Resultado: camas recibe a lo más unas pocas llamadas por minuto, y la recuperación comienza cerca de un minuto después de que vuelve.

### Liberar un box

El simulador libera por clave y **anula esa clave**, de modo que una petición atrasada ya no puede asignar. Si la atención comenzó con una respuesta perdida, el procesador espera a que venza la demora máxima, consulta `GET /estado` y libera solo si el box es distinto al de la atención (FR30). Si camas está caído, la liberación queda guardada y también se reintenta.

### Dos relojes

- **Reloj de la urgencia:** mide esperas. En operación usa la hora real. En la demo avanza con los eventos, porque los datos son del 16-12-2026 y con la hora real todos figurarían atrasados.
- **Reloj técnico:** mide pausas y reintentos, siempre en tiempo real. Las pruebas lo reemplazan para simular dos horas en milisegundos.

Las horas sin zona se interpretan como `America/Santiago`, configurable, y también se aceptan horas con zona (D24). Se guardan como instantes.

### Logs

El historial le explica al jefe de turno qué pasó con una persona; el log muestra a quien opera el sistema cómo está funcionando.

| Nivel | Cuándo | Ejemplos |
|---|---|---|
| INFO | Funcionamiento normal | Evento aceptado o duplicado, box asignado |
| WARN | Algo anómalo que el sistema maneja | Rechazo, reintento, persona pendiente de box, alerta |
| ERROR | Falla propia que alguien debe revisar | No se pudo guardar en la base |

Cada línea usa `clave=valor` e incluye los identificadores del caso, de modo que buscar `PAC-103` muestra su historia completa:

```text
WARN  paciente=PAC-103 camas intento=1 resultado=DEMORA ms=3000
INFO  paciente=PAC-103 camas intento=2 resultado=ASIGNADO box=BOX-3 ms=1240
```

### Simulador

- Implementa `POST /asignar`, `GET /estado` y la extensión `POST /liberar`.
- Guarda sus asignaciones en un archivo propio, para no olvidarlas al reiniciarse.
- Una falla 503 no asigna box. Una respuesta lenta **sí** lo asigna aunque el cliente ya no espere: es el caso que pone a prueba la idempotencia.
- Sin boxes libres responde 409 con motivo `SIN_BOXES`, distinto de la falla 503 (D14). Tiene 8 boxes, configurable.
- `POST /liberar` recibe la clave, y demora y falla igual que `POST /asignar`.
- La semilla repite la secuencia de demoras y fallas. Las pruebas también pueden fijar una secuencia exacta, como falla, falla, éxito (CA5).
- En modo rápido, el tiempo máximo del conector se divide también por 10.

## 7. Decisiones técnicas

Las decisiones tomadas figuran como **Aprobada**. Alonso decidió cada punto, y las secciones 1 a 6 reflejan lo aprobado. La columna «Lo que asumió el borrador» se conserva para mostrar qué cambió.

| # | Pregunta | Opciones | Lo que asumió el borrador | Estado |
|---|---|---|---|---|
| A0 | ¿Lenguaje? | Java, Python | — | **Aprobada: Java 21** |
| **Bloque A** | **Entrada y salida** | | | |
| A1 | ¿Cómo llegan los eventos? | Llamada HTTP, cola de mensajes, HTTP con bandeja interna | Llamada HTTP | **Aprobada: llamada HTTP.** El volumen es bajo (máximo 42 eventos por hora) y el rechazo se informa al instante |
| A2 | ¿Qué recibe quien envía un evento duplicado o rechazado? | Códigos HTTP distintos, siempre 200 con el resultado | 201, 200 y 422 | **Aprobada: códigos distintos.** 201 aceptado, 200 duplicado, 422 rechazado con motivo |
| A3 | ¿Cómo recibe las alertas el jefe de turno? | Las consulta, se le envían en vivo, se llama a otro sistema | Las consulta, y quedan en el log | **Aprobada: lista y aviso en vivo**, con Server-Sent Events. Habría al menos 82 alertas en el día de los datos |
| A4 | ¿Cómo se carga `eventos.jsonl`? | Comando en Java, script con `curl`, carga interna al iniciar | Comando | **Aprobada: comando en Java** que llama a la API, muestra un resumen y acepta `--hasta` para detenerse a una hora |
| A5 | ¿Qué pasa si el jefe de turno envía dos veces el mismo pedido de box? | Indicar la persona, clave por pedido, no controlarlo | No lo definía: el segundo pedido tomaría a otra persona | **Aprobada: indicar la persona.** Repetir el pedido devuelve la misma solicitud |
| **Bloque B** | **Estructura** | | | |
| B1 | ¿Cómo se divide el sistema? | Un servicio, varios microservicios, dos procesos con la misma base | Un servicio | **Aprobada: un servicio** con módulos separados. Las reglas están conectadas y cada evento debe aplicarse completo o no aplicarse |
| B2 | ¿Framework? | Spring Boot, Quarkus, Java sin framework | Spring Boot 4 | **Aprobada: Spring Boot.** Cubre API, avisos en vivo, tareas periódicas, transacciones y métricas. La versión se confirma con Alonso al crear el proyecto |
| B3 | ¿Cómo se organiza el código? | Dominio aislado, capas tradicionales | Dominio aislado | **Aprobada: dominio aislado, versión simplificada** (hexagonal dentro de un monolito modular). Las reglas son Java puro; solo hay puertos para camas, base de datos y reloj |
| B4 | ¿Dónde vive el simulador? | Programa aparte, dentro del servicio, WireMock | Programa aparte | **Aprobada: programa aparte, en el mismo repositorio.** Solo se comunica por HTTP y guarda sus asignaciones en un archivo propio |
| B5 | ¿Herramienta de construcción? | Maven, Gradle | Maven | **Aprobada: Gradle**, con *wrapper* incluido en el repositorio |
| **Bloque C** | **Datos** | | | |
| C1 | ¿Dónde se guarda el estado? | PostgreSQL, SQLite, H2 | PostgreSQL | **Aprobada: PostgreSQL.** Permite más de una copia del servicio; a cambio, ejecutar el sistema completo requiere Docker |
| C2 | ¿Qué se guarda? | Estado actual más historial, solo eventos y se reconstruye | Estado más historial | **Aprobada: estado más historial**, guardados juntos. También se guarda cada evento tal como llegó, para detectar duplicados y poder recalcular |
| C3 | ¿Cómo se accede a los datos? | SQL directo, JPA, ambas | SQL directo | **Aprobada: ambas.** JPA por defecto y SQL a mano solo para insertar sin duplicar o reservar filas. Las tablas se crean con Flyway |
| C4 | ¿Los eventos se procesan de a uno o en paralelo? | De a uno, en paralelo por persona | De a uno | **Aprobada: de a uno**, mediante la fila `control`. Hace predecible la saturación y sobra capacidad (máximo 5 eventos por minuto en los datos) |
| **Bloque D** | **Camas y fallas** | | | |
| D-1 | ¿El jefe de turno espera el box o consulta después? | Respuesta inmediata y consulta, espera de hasta unos 10 s | Respuesta inmediata | **Aprobada: respuesta inmediata** (202). El resultado llega por el canal en vivo |
| D-2 | ¿Las solicitudes van de a una o en paralelo? | De a una por prioridad, en paralelo | De a una | **Aprobada: de a una**, por prioridad. Si una queda pendiente, se sigue con la próxima. Caben unas 800 por hora y el máximo en los datos es 8 |
| D-3 | ¿Reintentos propios o con librería? | Propios, Resilience4j, reintentos de Spring | Propios | **Aprobada: código propio, sin circuit breaker.** El 60% de los intentos fracasa en un día normal, así que un circuit breaker no distinguiría una caída; la pausa compartida cubre esa función |
| D-4 | ¿Qué pausas hay entre reintentos? | Valores por definir | Breves al inicio; luego de 5 a 60 s | **Aprobada:** 0,5 s y 1 s entre los intentos inmediatos; para las personas pendientes, una pausa compartida que se duplica de 5 a 60 s. Configurables |
| D-5 | ¿Una respuesta lenta del simulador asigna box? | Sí, no | Sí | **Aprobada: sí.** El box se asigna al recibir la petición y la demora viene después; una falla 503 no asigna |
| D-6 | ¿Cómo libera boxes el simulador y cómo avisa que no quedan? | Detalle de la extensión propia | Por clave, y respuesta 409 | **Aprobada: por clave**, con `POST /liberar`. Sin boxes responde 409 con motivo `SIN_BOXES`. Liberar demora y falla igual que asignar. 8 boxes, configurable |
| **Bloque E** | **Tiempo** | | | |
| E1 | ¿Qué hora usa la demo, si los datos son del 16-12-2026? | Avanza con los eventos, hora real, reloj acelerado | Avanza con los eventos | **Aprobada: la de los eventos** en la demo y la hora real en operación normal, según configuración. Camas siempre usa tiempo real |
| E2 | ¿Cada cuánto se revisan los atrasos? | 10 s, 30 s, 1 min, alarma por persona | No lo definía | **Aprobada: cada 30 segundos**, configurable. Equivale a un 5% del objetivo de C2. La cola se calcula al consultarla, así que siempre es exacta |
| E3 | ¿En qué zona horaria están los eventos? | Chile continental, UTC, sin zona | Chile continental | **Aprobada: Chile continental** (`America/Santiago`), configurable. Se guarda como instante y se aceptan horas con zona |
| **Bloque F** | **Calidad y entrega** | | | |
| F1 | ¿Contra qué base corren las pruebas? | La misma base real en contenedor, base en memoria | Base real en contenedor | **Aprobada: PostgreSQL real en contenedor.** Las pruebas de reglas no necesitan Docker |
| F2 | ¿Cómo se exponen las métricas? | Actuator, endpoint propio | Actuator | **Aprobada: endpoint propio** `GET /metricas`, calculado desde la base para no perderlas al reiniciar |
| F3 | ¿Cómo se ejecuta todo? | Docker Compose, manual | Docker Compose | **Aprobada: Docker Compose** |
| F4 | ¿Se suben los archivos entregados al repositorio? | Sí, no | Sí | **Aprobada: sí**, sin modificarlos. Alonso confirmó que se pueden publicar |
| F5 | ¿Pruebas automáticas en GitHub? | Sí, no | No lo definía | **Aprobada: sí**, con GitHub Actions |
| **Bloque G** | **Detalles encontrados en la revisión final** | | | |
| G1 | ¿Qué eventos hacen evaluar la saturación? | Solo los aceptados, todos | Contradictorio entre spec y prototipo | **Aprobada: solo los aceptados.** Da las mismas 11 alertas, y un duplicado no debe tener efecto |
| G2 | ¿Cuántas alertas recibe una persona pendiente de box que sigue fallando? | Una, una por cada ciclo fallido | No lo definía | **Aprobada: una por persona** |
| G3 | Con varias copias del servicio, ¿cómo llega el aviso en vivo a todas? | Leer avisos nuevos desde la base, `LISTEN/NOTIFY`, no cubrirlo | No lo definía | **Aprobada: leer avisos nuevos desde la base**, cada segundo. Cada conexión retoma donde quedó |
| G4 | ¿En qué lenguaje se configura Gradle? | Kotlin, Groovy | No lo definía | **Aprobada: Kotlin** |
| G5 | ¿Qué versión de Spring Boot? | La estable con soporte vigente, otra | Spring Boot 4 | **Aprobada: 4.2.0** |
| **Bloque H** | **Seguridad** (sin autenticación, fuera de alcance según el enunciado, ni autorización, que depende de ella) | | | |
| H1 | ¿Quién puede llegar a los servicios? | Solo el mismo computador, toda la red | No lo definía | **Aprobada: solo el mismo computador.** La base de datos se publica solo en 127.0.0.1 (spec.md, D66) |
| H2 | ¿Qué límites tienen los datos de entrada? | Tamaño y formato acotados, solo campos obligatorios | Solo campos obligatorios | **Aprobada: tamaño y formato acotados.** Códigos y boxes de hasta 50 letras, números y guiones |
| H3 | ¿Qué se escribe en los logs y en los errores? | Solo identificadores y resultado, contenido completo | No lo definía | **Aprobada: solo identificadores y resultado** |
| H4 | ¿Dónde va la contraseña de la base? | Archivo local sin versionar, fija en el repositorio | No lo definía | **Aprobada: archivo local sin versionar**, con un ejemplo en el repositorio |
| H5 | ¿Cómo se detectan librerías vulnerables? | Dependabot, revisión manual, nada | No lo definía | **Descartada:** aporta poco en un desafío de corta duración |
| **Bloque I** | **Logs y calidad del código** | | | |
| I1 | ¿Qué se registra en el log y con qué nivel? | Cada resultado de negocio con niveles definidos, solo errores | Solo decía qué no registrar (H3) | **Aprobada: cada resultado de negocio**, con los niveles de la sección 6 |
| I2 | ¿Cómo se sigue un caso de principio a fin en el log? | Identificadores en cada línea, texto libre | No lo definía | **Aprobada: identificadores en cada línea**, con formato `clave=valor` |
| I3 | ¿En qué idioma se escribe el código? | Español para el dominio, todo en inglés | Español, sin preguntarlo | **Aprobada: español para el dominio** y términos técnicos en inglés |
| I4 | ¿Qué reglas de clean code se aplican y cómo se vigilan? | Reglas acordadas con formato automático, solo revisión manual | No lo definía | **Aprobada: reglas de la sección 12**, con formato automático comprobado en cada construcción |
| I5 | ¿Qué patrones de diseño se usan? | Solo donde resuelven un problema concreto, catálogo amplio | Usados sin nombrarlos | **Aprobada: solo donde resuelven un problema concreto** (sección 12) |
| **Bloque J** | **Detalles acordados al construir** | | | |
| J1 | ¿Nombre base de los paquetes? | `cl.urgencia`, uno con el nombre del autor | — | **Aprobada: `cl.urgencia`** y `cl.camas` para el simulador (T1) |
| J2 | ¿Estilo del formato automático? | Palantir, Google | — | **Aprobada: Palantir**, con Spotless (T1) |
| J3 | ¿Puertos? | — | — | **Aprobada: 8080** para urgencia y **8081** para camas, configurables (T1) |
| J4 | ¿Versión de Gradle? | — | — | **Aprobada: 9.9.4** (T1) |
| J5 | ¿Cómo se representa a la persona? | Una clase con su estado, una clase por estado | — | **Aprobada: una clase con su estado** y las horas de cada etapa (T3) |
| J6 | ¿Dónde se definen los tiempos objetivo? | Entregados desde fuera, fijos en la categoría | — | **Aprobada: entregados desde fuera**, para que sean configurables (T3) |
| J7 | ¿Cómo se vigila que el dominio siga aislado? | ArchUnit, módulo de Gradle aparte | — | **Aprobada: ArchUnit**, que también detecta el uso de la hora del sistema (T3) |
| J8 | ¿Cómo se divide el hito 1? | Slices con API, slices solo de reglas, por piezas | Por piezas | **Aprobada: 5 slices con API** y estado en memoria hasta el hito 2 |
| J9 | ¿Qué recibe quien envía algo que no es un evento legible? | 400 y 413, o 422 para todo | — | **Aprobada: 400** si no es JSON y **413** si supera 10 KB |
| J10 | ¿Cómo se validan y convierten las peticiones? | DTO plano y `Result`, un DTO por tipo con mapper, clase propia que lee el JSON | Clase propia | **Aprobada: DTO plano**, con anotaciones para los datos comunes, y el dominio revisa los propios de cada tipo (T4) |
| J11 | ¿Qué estructura y estilo de código se usan? | Los de Asteroid Alert, proyecto anterior de Alonso; otros | Paquetes `dominio`, `aplicacion`, `api` y `persistencia` | **Aprobada: los de Asteroid Alert**: `domain` (`model`, `ports`, `service`) e `infrastructure` (T4) |
| J12 | ¿Cómo se documenta la API? | Anotaciones ahora y Swagger después, todo ahora | — | **Pedida por Alonso: anotaciones ahora** (`@Operation`, `@ApiResponses`), como en Asteroid Alert. El Swagger se genera con `springdoc` en el hito 6 (spec.md, D70) |
| J13 | ¿Cómo se versiona la API? | En la ruta, en un encabezado, sin versión | Sin versión | **Pedida por Alonso: en la ruta**, con `/api/v1`. No aplica al simulador, cuyas rutas define el archivo entregado (T8) |

## 8. Riesgos

| Riesgo | Mitigación |
|---|---|
| Se pierde la respuesta, pero el box quedó asignado | Misma clave en todos los intentos |
| Dos instancias toman la misma solicitud | Reserva en la base de datos, además de la clave |
| Muchas solicitudes seguidas con camas lento | Se atienden en orden. Cada una puede tardar hasta 10,5 s y la cola sigue disponible |
| Los boxes de los eventos no pasan por el sistema de camas | Se registran como advertencia si chocan (D4). El simulador solo conoce los que él asignó |
| Quien evalúa no tiene Docker | Las pruebas del dominio corren sin él y GitHub Actions muestra el resultado de todas |
| Los datos muestran hasta 25 personas en atención con 8 boxes | Habrá muchas advertencias al cargar el día; el README lo explica |
| Sin autenticación, cualquiera que llegue a la API puede enviar eventos falsos | Los servicios solo aceptan conexiones del mismo computador; el README explica qué haría falta en un hospital real |

## 9. Pruebas

| Nivel | Qué comprueba | Criterios |
|---|---|---|
| Dominio, sin base de datos | Estados, orden, límites exactos (doble justo, 60 minutos), eventos desordenados | CA1, CA2, CA4 |
| Día completo | Los archivos entregados contra sus resultados esperados | CA7, CA8 |
| Integración con PostgreSQL | Duplicados, también simultáneos; reinicio a mitad de una solicitud | CA3 |
| Conector contra el simulador | Falla, falla, éxito; respuesta perdida; sin respuesta; sin boxes | CA5, CA6 |
| Caída de dos horas, con reloj técnico simulado | Nadie se pierde y la recuperación respeta el orden | CA9 |

## 10. Trazabilidad

| Parte | Requisitos |
|---|---|
| Eventos y estados | FR1, FR2, FR3, FR4, FR5, FR6, FR28 |
| Cola, tiempos y revisión periódica | FR7, FR8, FR9, FR10, FR11, FR12, FR29 |
| Conector y procesador de boxes | FR13, FR14, FR15, FR16, FR17, FR18, FR19, FR20, FR30, FR31, FR33, FR34, FR35 |
| Saturación y entrega de alertas | FR21, FR22, FR32 |
| Simulador | FR23, FR24, FR25 |
| Registro, métricas y logs | FR26, FR27, FR38 |
| Seguridad básica | FR36, FR37 |

### Prueba de cada requisito (T33)

| Requisitos | Pruebas que los cubren |
|---|---|
| FR1, FR2 | `EventoTest`, `EventoRequestTest`, `EventoControllerTest` |
| FR3 | `TransaccionTest`, `EventoControllerTest` (repetidos y `event_id` reutilizado) |
| FR4, FR5, FR28 | `TablaDeEstadosTest`, `ColaControllerTest` (CA4) |
| FR6 | `HistorialYAtrasosTest` |
| FR7 | `TiemposObjetivoTest` |
| FR8, FR9 | `ColaTest`, `PersonaEnColaTest`, `ColaControllerTest` (CA1 y CA7) |
| FR10, FR11 | `EscalamientoTest`, `ColaControllerTest` (CA2) |
| FR12, FR29 | `HistorialYAtrasosTest`, `RelojRealTest`, `RevisionPeriodicaTest` |
| FR13, FR35 | `SolicitudServiceImplTest`, `AsignacionControllerTest` |
| FR14, FR15, FR16 | `ProcesadorSolicitudesTest` (CA5), `CamasHttpTest`, `CaidaDeCamasTest` |
| FR17, FR31, FR33, FR34 | `ProcesadorSolicitudesTest` (CA6), `AsignacionControllerTest` |
| FR18 | `ProcesadorSolicitudesTest`, `CaidaDeCamasTest` (CA9) |
| FR19 | `AsignacionControllerTest` (la cola responde mientras camas demora) |
| FR20, FR30 | `ProcesadorSolicitudesTest` (liberaciones) |
| FR21, FR22 | `ReglaSaturacionTest`, `AlertaControllerTest`, `DiaCompletoTest` (CA8) |
| FR32 | `AvisosEnVivoTest`, `AvisosEnPostgresTest`, `AvisoServiceImplTest` |
| FR23, FR24, FR25 | `SimuladorCamasTest`, `AzarTest`, `CamasControllerTest` |
| FR26 | `HistorialYAtrasosTest`, `PersonaServiceImplTest`, `PersonaControllerTest` |
| FR27 | `MetricasServiceImplTest`, `AsignacionControllerTest` |
| FR36, FR37 | `EventoRequestTest`, `EventoControllerTest`, `GlobalExceptionHandlerTest` |
| FR38 | `EventoControllerTest`, `AsignacionControllerTest` (líneas del log) |

## 11. Partes cuya lógica define Alonso

Son piezas cortas que concentran decisiones de negocio y conviene dominar para la defensa:

1. El orden de la cola (R3).
2. La regla de escalamiento y su motivo (R4).
3. La política de reintentos y pausas (R5, D3).

## 12. Convenciones de código

### Reglas

- Nombres tomados de la spec: español para los conceptos de urgencia e inglés para los términos técnicos (`TriageController`).
- Métodos cortos, con un solo propósito.
- Fuera del dominio se prefieren las herramientas de Spring (validaciones, configuración, mappers) antes que código propio.
- DTO como `record` planos; servicios `XServiceImpl` que implementan `XUseCase`, creados en `BeanConfig`.
- Un rechazo esperable se devuelve con `Result`; el código HTTP se decide en `web`.
- Tipos explícitos en vez de `var`.
- Objetos inmutables en el dominio.
- Sin valores sueltos: cada límite tiene nombre o está en la configuración.
- Comentarios solo para explicar por qué, citando el requisito cuando ayude.
- Formato automático: la construcción falla si el código no lo cumple.

### Patrones

| Patrón | Dónde | Qué resuelve |
|---|---|---|
| Puertos y adaptadores | Camas, base de datos, reloj | Reemplazarlos en las pruebas |
| Repository | Acceso a datos | Separar las reglas de la base |
| Máquina de estados | Estados de la persona | Que no exista una transición imposible |
| Bandeja de salida (*outbox*) | Solicitudes de box | No perderlas si camas o el servicio se cae |

No se agrega un patrón sin un problema concreto. Por ejemplo, C1 a C5 no usan Strategy: solo difieren en su tiempo objetivo.
