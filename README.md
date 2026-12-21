# Urgencia: quién sigue y a quién se le pasó el tiempo

Servicio que recibe los eventos de una urgencia ficticia y responde en todo momento quién sigue en la cola, quién excedió su tiempo objetivo y cuándo la sala está saturada. Además, pide box a un sistema de camas lento e inestable sin duplicar asignaciones ni perder personas.

> Datos 100 % ficticios (`05_urgencia/`). No corresponden a personas ni registros reales.

| Documento | Contenido |
|---|---|
| [`spec.md`](spec.md) | Qué hace el sistema y por qué: requisitos (FR), criterios de aceptación (CA) y decisiones (D1 a D70) |
| [`plan.md`](plan.md) | Cómo se construye: arquitectura, decisiones técnicas, riesgos y pruebas |
| [`tasks.md`](tasks.md) | Las 33 tareas en orden, con su verificación |
| [`postman/`](postman/) | Colección para probar la API a mano |

## Cómo ejecutar

Requisito: Docker. Java no es necesario, porque las imágenes se compilan dentro de Docker.

```bash
cp .env.example .env
```

Cambiar la contraseña en `.env`; ese archivo no se sube al repositorio. Luego:

```bash
docker compose up -d --build
```

La primera vez demora un par de minutos. Levanta tres contenedores:

| Contenedor | Dirección | Documentación |
|---|---|---|
| Servicio de urgencia | http://localhost:8080/api/v1 | http://localhost:8080/swagger-ui.html |
| Simulador de camas | http://localhost:8081 | http://localhost:8081/swagger-ui.html |
| PostgreSQL | localhost:5432, base y usuario `urgencia` | — |

Todo se publica solo en `127.0.0.1`: nada es accesible desde la red.

### Cargar el día y probar

Cargar los eventos hasta las 12:00 (sin `--hasta`, se carga el día completo):

```bash
docker compose run --rm cargador --hasta=2026-12-16T12:00
```

El resultado esperado es 161 eventos enviados: 152 aceptados, 5 duplicados y 4 rechazados (EV-9001, EV-9003, EV-9004 y EV-0111).

Ver la cola:

```bash
curl -s localhost:8080/api/v1/cola
```

Pedir box para la persona que sigue (con los datos hasta las 12:00 es PAC-204):

```bash
curl -s -X POST localhost:8080/api/v1/asignaciones -H 'Content-Type: application/json' -d '{"paciente_id":"PAC-204"}'
```

Ver las solicitudes, alertas y métricas:

```bash
curl -s localhost:8080/api/v1/asignaciones
```

```bash
curl -s localhost:8080/api/v1/alertas
```

```bash
curl -s localhost:8080/api/v1/metricas
```

Recibir las alertas y los boxes asignados en vivo:

```bash
curl -N localhost:8080/api/v1/avisos/en-vivo
```

Simular una caída de camas. Mientras está apagado, la cola sigue respondiendo y quien pida box queda pendiente:

```bash
docker compose stop camas
```

```bash
docker compose start camas
```

Para la demo, `MODO_RAPIDO=true` en `.env` divide por 10 las demoras del simulador y las pausas del servicio. Los puertos se cambian con `PUERTO_URGENCIA`, `PUERTO_CAMAS` y `PUERTO_BASE`.

Apagar todo (los datos se conservan; con `-v` se borran):

```bash
docker compose down
```

### Pruebas

Requisito: Java 21 y Docker. Las pruebas con base de datos usan un PostgreSQL real en contenedor (Testcontainers).

```bash
./gradlew build
```

Las reglas del dominio no necesitan Docker:

```bash
./gradlew :servicio-urgencia:test --tests 'cl.urgencia.domain.*'
```

GitHub Actions ejecuta `./gradlew build` en cada subida.

## Arquitectura

```mermaid
flowchart LR
  T([Sistema de triage]) -->|eventos| API
  J([Jefe de turno]) -->|cola, alertas,<br/>pedir box| API
  subgraph SU [Servicio de urgencia]
    direction LR
    API[API REST] --> M[Motor de reglas]
    R[Revisión cada 30 s] --> M
    M --> DB[(PostgreSQL)]
    P[Procesador de box] <--> DB
  end
  P -->|HTTP, máx. 3 s| C([Simulador de camas])
```

- **Dos programas independientes:** el servicio de urgencia y el simulador de camas. Solo se comunican por HTTP.
- **Hexagonal:** las reglas de negocio (`domain/`) son Java puro, sin Spring, sin base de datos y sin la hora del sistema. Una prueba de ArchUnit lo exige.
- **Idea central:** pedir un box solo guarda una solicitud. Otro proceso llama a camas, por eso una caída de camas no detiene ni los eventos ni la cola.
- **Stack:** Java 21, Spring Boot 4, PostgreSQL 17 con Flyway, Gradle, JUnit 5, Testcontainers y ArchUnit.

## Modelo de estados

### Estados de una persona

```mermaid
flowchart LR
  L[Llegó] -->|triage| E[En espera]
  E -->|inicio_atencion| A[En atención]
  A -->|alta u hospitalizacion| X[Egresada]
  I(( )) -->|llegada| L
```

Cualquier otro evento se rechaza con su motivo, sin cambiar el estado (FR4). Algunos ejemplos son un alta antes del triage o una segunda llegada.

Mientras está **en espera**, la persona está en la cola, que se ordena así (FR8):

1. Categoría efectiva: la del triage, o una más grave si hubo escalamiento.
2. Minutos de espera, de mayor a menor.
3. En caso de empate: categoría original más grave, llegada más temprana y orden del triage.

Si excede su tiempo objetivo, se emite una sola alerta. En C3, C4 o C5, si espera **más** del doble de su objetivo sube una categoría, una sola vez, con su motivo (`escalada de C4 a C3: espera 245 min > 2 x 120 min`).

### Solicitud de box

Cada persona tiene a lo más una solicitud de box, con una sola clave (`box-` + UUID) que se usa en todos sus intentos (FR15). La solicitud tiene **dos dimensiones independientes**:

- **Situación:** si la persona tiene box o en qué va el pedido. Es lo que ve el jefe de turno.
- **Liberación:** qué falta hacer en camas con esa clave. Es trabajo interno del procesador.

Una solicitud puede estar, por ejemplo, `ASIGNADA` y a la vez `POR_LIBERAR`: la persona recibió BOX-2, comenzó su atención en BOX-5, y BOX-2 todavía no se devuelve a camas. Separarlas evita perder cualquiera de los dos datos.

#### Situación

```mermaid
flowchart LR
  I(( )) -->|pedir box| S
  subgraph ESPERA [Esperando box: sigue en la cola]
    direction LR
    S[SOLICITADA] -->|el procesador<br/>la toma| C[EN_CURSO]
    C -->|sin box| P[PENDIENTE]
    P -->|reintento| C
    S -.->|sin intentar| P
  end
  C -->|camas entrega<br/>un box| A([ASIGNADA])
  ESPERA -.->|comienza la atención| X([CANCELADA])
```

| Situación | Qué significa | En la cola |
|---|---|---|
| `SOLICITADA` | El pedido se guardó y se respondió 202. Todavía no se llama a camas | `{"situacion": "SOLICITADA", "box": null}` |
| `EN_CURSO` | Un procesador la reservó por 15 s y está llamando a camas. Nadie más la toma mientras la reserva esté vigente | `EN_CURSO` |
| `ASIGNADA` | Camas entregó un box. Se envía el aviso en vivo `BOX_ASIGNADO`. La persona **sigue en la cola** hasta su `inicio_atencion` (FR13) | `{"situacion": "ASIGNADA", "box": "BOX-3"}` |
| `PENDIENTE` | Sin box por ahora, con un motivo. Se emite **una sola** alerta `PENDIENTE_BOX` por persona, aunque quede pendiente varias veces (FR17) | `PENDIENTE` |
| `CANCELADA` | La atención comenzó antes de recibir box. Se detienen los reintentos (FR30) | La persona ya no está en la cola |

La línea punteada «sin intentar» ocurre cuando alguien antes en la cola quedó sin box: las solicitudes nuevas que vienen detrás pasan a `PENDIENTE` sin llamar a camas. Si el servicio se reinicia con una solicitud `EN_CURSO`, su reserva vence y otro procesador la retoma con la misma clave.

Una persona sin solicitud aparece con `"solicitud_box": null`: es la situación *sin solicitar* de la spec.

**Motivos de pendiente** (FR31). Distinguirlos cambia lo que se hace después:

| Motivo | Cuándo | Qué se hace |
|---|---|---|
| `NO_RESPONDE` | Los 3 intentos terminaron en falla 503, demora de más de 3 s o sin conexión | Se espera la pausa compartida, que se duplica en cada fracaso: 5, 10, 20, 40 y 60 s |
| `SIN_BOXES` | Camas respondió que no hay boxes libres | No se gastan los reintentos inmediatos: camas sí responde, así que insistir no sirve. Se reintenta apenas se libera un box, sin esperar la pausa, o al vencer la pausa (D57 y D65) |
| `RESPUESTA_INESPERADA` | Camas respondió algo que el contrato no contempla | No se reintenta de inmediato y se registra como error en el log |

**Una sola a la vez y en orden** (FR34 y D20). El procesador toma solo la primera solicitud que espera box, según el orden **vigente** de la cola, no el orden en que se pidieron. Si esa persona queda pendiente, las demás solicitudes nuevas quedan pendientes sin intentar. Así nadie menos urgente recibe box antes que una persona pendiente más urgente, y camas no recibe una ráfaga de llamadas durante una caída.

#### Liberación

```mermaid
flowchart LR
  E1([egreso, o atención<br/>en otro box]) --> L[POR_LIBERAR]
  E2([cancelada durante<br/>una llamada<br/>o estando pendiente]) --> V[VERIFICAR]
  V -->|otro box<br/>o ninguno| L
  V -->|el mismo box<br/>de la atención| K([se conserva])
  L -->|camas confirma| F([LIBERADA])
```

Si camas no responde, `VERIFICAR` y `POR_LIBERAR` se mantienen y se reintentan con la pausa compartida.

| Liberación | Qué significa |
|---|---|
| *(vacía)* | No hay nada que hacer en camas |
| `VERIFICAR` | La atención comenzó mientras se pedía box. Pudo perderse una respuesta, así que no se sabe si camas alcanzó a asignar. Se consulta `GET /estado` antes de decidir |
| `POR_LIBERAR` | Hay que llamar a `POST /liberar` con la clave. Camas libera el box, si tiene, y **anula la clave**: una llamada atrasada con esa clave ya no puede asignar |
| `LIBERADA` | Camas confirmó. El box queda libre para la siguiente persona, y las personas pendientes por falta de boxes se reintentan de inmediato |

Qué provoca cada una (D60):

| Evento | Situación de la solicitud | Qué pasa |
|---|---|---|
| `inicio_atencion` | `SOLICITADA` | Se cancela. Nunca se llamó a camas con esa clave, así que no hay nada que liberar |
| `inicio_atencion` | `EN_CURSO` o `PENDIENTE` | Se cancela y queda en `VERIFICAR`. Si hay una llamada en curso, se espera su resultado |
| `inicio_atencion` en el mismo box asignado | `ASIGNADA` | Nada: la persona usa el box que se le dio |
| `inicio_atencion` en otro box | `ASIGNADA` | Advertencia «BOX-5 es distinto del box asignado BOX-2», y BOX-2 queda `POR_LIBERAR` |
| `alta` u `hospitalizacion` | Con box | El box queda `POR_LIBERAR` (FR20) |

Las liberaciones van antes que las asignaciones, porque cada box liberado puede destrabar a una persona pendiente. Si camas no responde, también esperan la pausa compartida. Cada cambio queda en `GET /personas/{id}/registro`.

## Puntos adicionales del enunciado

El enunciado indica tres puntos que suman. Los tres están implementados y probados.

### Registro de cada cambio de estado (FR26)

Cada persona tiene su historial: cambios de estado, rechazos, advertencias, escalamientos, alertas y cada paso de su solicitud de box. Cada entrada lleva la hora, el motivo y el evento que la provocó.

```bash
curl -s localhost:8080/api/v1/personas/PAC-104/registro
```

Con los datos entregados, el registro de PAC-104 cuenta su caso completo:

| Hora | Tipo | Detalle |
|---|---|---|
| 06:55 | `CAMBIO_ESTADO` | llegada: LLEGO |
| 07:00 | `CAMBIO_ESTADO` | triage C4: EN_ESPERA |
| 09:02 | `ALERTA` | PAC-104 espera 122 min > objetivo 120 min de C4 |
| 11:08 | `ESCALAMIENTO` | escalada de C4 a C3: espera 248 min > 2 x 120 min |
| 11:20 | `CAMBIO_ESTADO` | inicio_atencion en BOX-8: EN_ATENCION |

La alerta y el escalamiento aparecen a la hora en que se detectaron (D40).

| Prueba | Qué comprueba |
|---|---|
| `HistorialYAtrasosTest` | Cada cambio y cada rechazo quedan en el historial, y el escalamiento queda una sola vez |
| `PersonaControllerTest` | El registro completo de PAC-104 por HTTP, con su escalamiento, y el 404 de una persona sin registro |

### Eventos desordenados (FR28 y D6)

El LEEME advierte que los eventos no vienen ordenados y que hay tres fuera de orden a propósito. La regla tiene dos casos:

- **Entre personas distintas**, el desorden se tolera: la cola sale igual sin importar el orden de llegada.
- **Dentro de una misma persona**, un evento con hora anterior a su último evento aceptado se rechaza con `HORA_ANTERIOR`, porque daría esperas negativas.

| Prueba | Qué comprueba |
|---|---|
| `ColaTest` | La cola se ordena igual sin importar en qué orden lleguen las personas |
| `TablaDeEstadosTest` | Una hora anterior se rechaza, la misma hora se acepta, y la hora solo se compara con la de la misma persona |
| `DiaCompletoTest` | `eventos.jsonl` procesado tal como viene, con sus eventos desordenados y repetidos, coincide con la cola, los duplicados y los rechazos entregados (CA7) y con las 11 alertas de saturación (CA8) |

### Métricas de reintentos y de tiempos excedidos (FR27)

```bash
curl -s localhost:8080/api/v1/metricas
```

| Campo | Qué cuenta |
|---|---|
| `asignar`, `liberar`, `consultar_estado` | Para cada operación con camas: intentos, **reintentos**, fallas (503 o sin conexión), demoras de más de 3 s, respuestas sin boxes y exitosos |
| `personas_pendientes` | Personas que hoy esperan box sin tenerlo |
| `personas_que_excedieron_objetivo` | Personas que excedieron su **tiempo objetivo** |

Las métricas se calculan desde la base (la tabla `intento_camas` y las alertas), no con contadores en memoria. Por eso sobreviven a un reinicio y se pueden auditar llamada por llamada.

| Prueba | Qué comprueba |
|---|---|
| `MetricasServiceImplTest` | Un escenario conocido da exactamente los valores esperados en cada campo |
| `AsignacionControllerTest` | La respuesta HTTP de `/metricas` con camas caído, junto con la persona pendiente en la cola |

## Decisiones

El proyecto registra **70 decisiones de comportamiento** en [`spec.md`](spec.md), sección 9 (D1 a D70), y **51 decisiones técnicas** en [`plan.md`](plan.md), sección 7 (A0 a J13). Cada una se planteó con opciones, datos, pros y contras, y quedó registrada con su razón antes de escribir el código.

Aquí están las que más influyen en el comportamiento, agrupadas por tema. En cada tabla, la última columna dice qué se sacrificó: ninguna decisión es gratis.

### 1. Cómo se interpretó el enunciado

El enunciado y los archivos entregados dejan puntos abiertos. Estos son los que cambian el resultado:

| Pregunta | Opciones | Elegida | Qué se sacrifica |
|---|---|---|---|
| ¿Cuándo se evalúa la saturación? (D1, G1) | Al procesar cada evento; cada minuto | **Después de cada evento aceptado**, con la hora más reciente ya procesada | Si nadie envía eventos, la saturación no se reevalúa sola. Se eligió porque es la única forma de reproducir exactamente las 11 alertas entregadas (CA8) |
| ¿Qué hora usa la demo, si los datos son del 16-12-2026? (D39, E1) | Avanza con los eventos; hora real; reloj acelerado | **Dos relojes.** El de la urgencia avanza con los eventos en la demo y usa la hora real en operación. El técnico, para pausas y reintentos, es siempre real | Más complejidad: dos relojes que explicar y probar. Con solo la hora real, todas las personas figurarían con días de espera |
| ¿Un `inicio_atencion` en un box ocupado se rechaza? (D4) | Rechazar; aceptar con advertencia | **Aceptar con advertencia** `BOX_OCUPADO` | La cola no protege contra un box en conflicto. Pero el evento informa algo que ya ocurrió, y rechazarlo contradice la cola esperada |
| ¿Se aceptan eventos fuera de orden? (D6) | Rechazarlos; aceptarlos siempre; aceptar entre personas distintas | **Entre personas distintas sí; dentro de una misma persona, no** (`HORA_ANTERIOR`) | Un evento atrasado de una persona se pierde. Aceptarlo daría esperas negativas o incoherentes |
| ¿Cómo se desempata la cola? (D15, D16) | El enunciado no lo define | Categoría efectiva, espera, **categoría original**, **llegada** y orden de registro del triage | Es una interpretación propia. La categoría original es el único juicio clínico disponible, y el orden de registro nunca empata |
| ¿La espera se mide en minutos o segundos? (D29) | Segundos exactos; minutos completos | **Minutos completos** para comparar y mostrar; la hora exacta, para ordenar | Un atraso de 30 segundos no cuenta. Evita motivos contradictorios como «espera 120 min > 2 x 60 min» |
| ¿Reenviar un evento rechazado es un duplicado? (D10, D33) | Duplicado; nuevo intento | **Duplicado**, con el motivo original. Mismo `event_id` con datos distintos: se rechaza | Para corregir un evento hay que enviarlo con otro `event_id`. A cambio, un `event_id` tiene siempre un solo resultado |
| ¿Las horas sin zona en qué zona están? (D24, D30) | Chile continental; UTC | **America/Santiago**, configurable, y se aceptan horas con zona | Una hora que se repite con el cambio de hora toma la primera. Una que no existió se corre a la siguiente válida |

### 2. Arquitectura y datos

| Pregunta | Opciones | Elegida | Qué se sacrifica |
|---|---|---|---|
| ¿Cómo se divide el sistema? (B1, B4) | Un servicio; microservicios; dos procesos con la misma base | **Un servicio** con módulos separados, más el **simulador como programa aparte** que solo habla por HTTP | No se escala por partes. Pero las reglas están conectadas, y cada evento debe aplicarse completo o no aplicarse |
| ¿Cómo se organiza el código? (B3, J7) | Dominio aislado (hexagonal); capas tradicionales | **Dominio aislado**: las reglas son Java puro, sin Spring, base de datos ni hora del sistema. ArchUnit lo exige en cada construcción | Más clases: puertos y adaptadores. A cambio, las reglas se prueban en milisegundos y una caída de dos horas se simula con un reloj falso |
| ¿Dónde se guarda el estado? (C1, D13) | PostgreSQL; SQLite; H2 | **PostgreSQL** | Ejecutar el sistema completo requiere Docker. A cambio, el estado sobrevive a un reinicio y se permite más de una copia del servicio |
| ¿Qué se guarda? (C2) | Estado actual más historial; solo eventos, reconstruyendo | **Estado actual más historial**, en la misma transacción, y cada evento tal como llegó | Información duplicada entre estado e historial. A cambio, la cola se consulta sin recalcular y cada cambio se explica después |
| ¿Eventos de a uno o en paralelo? (C4) | De a uno; en paralelo por persona | **De a uno**, bloqueando la fila `control` | Menos rendimiento. El máximo en los datos son 5 eventos por minuto, y la saturación depende del orden |

### 3. Asignación de box

Es la parte más delicada: camas demora hasta 6 s, falla 1 de cada 5 veces y puede caerse.

| Pregunta | Opciones | Elegida | Qué se sacrifica |
|---|---|---|---|
| ¿Quién inicia la asignación? (D2, D21, A5) | El sistema, automáticamente; el jefe de turno | **El jefe de turno, indicando para quién.** Solo se acepta la persona que sigue; si no, 409 con quién sigue | Un paso manual. A cambio, el jefe de turno conserva el control, y un pedido repetido no toma a otra persona |
| ¿El pedido espera el box? (D19, D-1) | Esperar hasta unos 10 s; responder de inmediato | **Responder 202 de inmediato**, y avisar el resultado en vivo | El resultado no está en la respuesta. Pero una solicitud tarda 4,4 s en promedio y cerca del 22% queda pendiente |
| ¿Cómo se evita dar dos boxes? (FR15, D22) | Sin control; una clave por intento; una clave por persona | **Una clave por solicitud**, la misma en todos los intentos, también tras quedar pendiente o reiniciar | Ninguno relevante. Sin la clave, el 45% de las solicitudes tendría más de un box, porque una respuesta lenta igual asigna |
| ¿De a una o en paralelo? (D20, D-2) | En paralelo; de a una por prioridad | **De a una, en el orden vigente de la cola** | Menos velocidad. Caben unas 800 por hora y el máximo en los datos es 8. En paralelo, alguien menos grave podría quedarse con el último box |
| ¿Reintentos propios o con librería? (D-3) | Resilience4j; reintentos de Spring; propios | **Código propio, sin circuit breaker** | Más código que mantener. El 60% de los intentos fracasa en un día normal, así que un circuit breaker no distinguiría una caída de un día normal |
| ¿Cuánto se reintenta? (D54, D55, D-4) | Valores por definir | **3 intentos** con pausas de 0,5 s y 1 s (máximo 10,5 s). Solo se reintentan la falla 503, la demora y la falta de conexión | Una persona puede quedar pendiente aunque camas se recupere en el segundo 11 |
| ¿Cómo se recupera de una caída larga? (D3, D56, D-4) | Reintentar a todos; pausa por persona; pausa compartida | **Pausa compartida** de 5 a 60 s. Tras cada pausa se prueba solo con la primera de la cola | La recuperación puede tardar hasta un minuto después de que camas vuelve. A cambio, en dos horas son unas 120 llamadas, no miles |
| ¿«Sin boxes» es igual que «no responde»? (D14, D57, D65) | Igual; distinto | **Distinto.** Sin boxes no gasta reintentos, y se reintenta apenas el sistema libera un box, sin esperar la pausa | Más casos que probar. Reintentar no libera un box, y esperar la pausa atrasaría a la persona sin razón |
| ¿Cómo se libera un box? (D23, D50) | Por número de box; por clave | **Por clave**, y liberar **anula la clave** | Una clave liberada no vuelve a servir. A cambio, una liberación repetida nunca quita el box de otra persona, y una asignación atrasada ya no puede asignar |
| ¿Y si la atención comienza mientras se pide box? (D12, D60) | Ignorarlo; liberar siempre; verificar | **Detener los reintentos y consultar `GET /estado`**: el mismo box se conserva, uno distinto se libera | Una llamada más a camas. A cambio, nunca se libera el box que la persona está usando |

### 4. Alertas y trazabilidad

| Pregunta | Opciones | Elegida | Qué se sacrifica |
|---|---|---|---|
| ¿Cómo recibe las alertas el jefe de turno? (D17, A3) | Consultarlas; en vivo; llamar a otro sistema | **Lista y aviso en vivo** con Server-Sent Events | Una conexión abierta por cliente. Con solo una lista, dependería de acordarse de mirar: hay al menos 82 alertas en el día |
| ¿Cómo llegan los avisos a varias copias del servicio? (D42, G3) | En memoria; `LISTEN/NOTIFY`; tabla leída cada segundo | **Tabla de avisos con número correlativo**, leída cada segundo | Hasta 1 s de retraso. A cambio, funciona con varias copias, y al reconectar se recibe lo perdido (`Last-Event-ID`) |
| ¿Cuántas alertas por persona? (D8, D25) | Una por cada revisión o intento; una por persona | **Una por persona** para el tiempo excedido y otra para quedar pendiente de box | Una persona que sigue esperando no vuelve a alertar. En una caída de dos horas, una por intento daría más de 100 alertas repetidas |
| ¿Cómo se explica después qué pasó? (FR26, D27, D62) | Solo log; historial por persona; ambos | **Historial por persona** (`/personas/{id}/registro`), **log `clave=valor`** con identificadores y **tabla de intentos** para las métricas | Más escritura en cada operación. A cambio, cada caso se sigue de principio a fin y las métricas sobreviven a un reinicio |

### 5. Seguridad y ejecución

La autenticación está fuera del alcance del enunciado. Igual se aplicaron medidas de bajo costo (D26):

| Pregunta | Elegida | Qué se sacrifica |
|---|---|---|
| ¿Quién llega a los servicios? (H1, D66, D67) | **Solo este computador.** Compose publica todos los puertos en `127.0.0.1`, incluida la base para un cliente gráfico | No se puede probar desde otro equipo de la red sin cambiar la configuración |
| ¿Qué entradas se aceptan? (H2, J9) | Códigos de hasta 50 letras, números y guiones; peticiones de hasta 10 KB (413); lo que no es JSON, 400 | Un código con otros caracteres se rechaza aunque sea legítimo |
| ¿Qué se escribe en logs y errores? (H3) | Solo identificadores y resultados; los errores no muestran detalles internos | Diagnosticar requiere cruzar el log con la base |
| ¿Dónde va la contraseña? (H4) | En `.env`, fuera del repositorio, con un `.env.example` | Hay que copiar el ejemplo antes de ejecutar |
| ¿Cómo se ejecuta? (F3, D68, D69) | Docker Compose, con imágenes compiladas dentro de Docker y un servicio `cargador` | La primera construcción tarda un par de minutos. A cambio, quien evalúa solo necesita Docker |

En un hospital real faltaría identificar quién envía cada evento y autorizar por rol. Se dejó fuera porque depende de la autenticación.

### Consecuencia visible en los datos

Con los datos entregados, hasta 25 personas aparecen en atención con solo 8 boxes, así que al cargar el día se ven muchas advertencias `BOX_OCUPADO`. Es esperado: por D4, la urgencia registra el evento y advierte, pero no lo rechaza.

## Uso de IA

### Herramientas y modelo

| Qué | Cuál | Para qué |
|---|---|---|
| Asistente | **Claude Code**, en la aplicación de escritorio de Claude (pestaña Code) | Leer el repositorio, escribir código y pruebas, ejecutar Gradle, Docker y el sistema real |
| Modelo | **Claude Opus 5.5** (`claude-opus-5-5`), en todas las sesiones del proyecto | Todo el trabajo: especificación, plan, código, pruebas y documentación |
| Método | Skill **spec-driven-development** de Claude Code | Guiar el orden: especificación, plan, tareas y una tarea a la vez |
| Apoyo | Plugin de **Postman** para Claude Code | Guía para mantener la colección de `postman/` |
| Reglas del proyecto | [`CLAUDE.md`](CLAUDE.md) | Instrucciones que Claude Code lee al iniciar cada sesión: qué leer primero, cómo trabajar y qué no puede hacer |

### Por qué spec-driven development

No quería que la IA escribiera código a partir de una idea vaga y que yo descubriera después qué había supuesto. Por eso trabajé con **spec-driven development**: primero se escribe y aprueba qué debe hacer el sistema, y el código viene después y se comprueba contra eso.

Mi instrucción al comenzar fue que no asumiera nada: cada punto que el enunciado no resolviera me lo preguntara con datos, opciones, pros y contras y una recomendación. Quería entender el programa completo, no solo recibirlo funcionando.

El proyecto siguió cuatro fases:

1. **[`spec.md`](spec.md): qué y por qué.** El problema, los requisitos numerados (FR1 a FR38), los criterios de aceptación (CA1 a CA9, tomados del enunciado, de los ejemplos entregados y de la pregunta de defensa) y las decisiones (D1 a D70). No menciona tecnologías.
2. **[`plan.md`](plan.md): cómo.** Arquitectura, stack, datos, API y las decisiones técnicas (A0 a J13), cada una con las opciones consideradas.
3. **[`tasks.md`](tasks.md): en qué orden.** 33 tareas en 6 hitos, cada una con los requisitos que cumple y cómo se verifica.
4. **Implementación, una tarea a la vez.** Para el hito 1 se escribió además una especificación por cada slice, en [`specs/`](specs/).

Cuando al construir apareció algo que los documentos no cubrían, se detuvo el trabajo, se me preguntó y la decisión se agregó a la spec antes de seguir. Así ocurrió, por ejemplo, con D65, que surgió al probar la recuperación de camas.

### Qué decidí yo

- **Todas las decisiones.** Las 121 decisiones registradas (70 en la spec y 51 en el plan) se me presentaron con opciones y una recomendación, y elegí yo. En varias no acepté la recomendación, y el plan conserva lo que asumía el borrador para mostrar qué cambió.
- **La lógica central.** En las tareas marcadas con 🧭 definí la lógica antes de que se escribiera una línea: el orden de la cola (T6), el escalamiento (T7) y los reintentos con camas (T24).
- **El alcance.** Qué entra y qué no: por ejemplo, la seguridad básica sin autenticación, y que el simulador fuera un programa aparte.

### Qué corregí

- **Estructura y estilo del código.** La primera propuesta usaba paquetes `dominio`, `aplicacion`, `api` y `persistencia`. Pedí seguir la estructura y el estilo de mi proyecto anterior, Asteroid Alert: `domain` (`model`, `ports`, `service`) e `infrastructure`, DTOs planos con `@JsonProperty` y servicios sin Spring.
- **Organización.** Pedí separar la carpeta `persistence` en `entities` y `repositories`.
- **Documentación de la API.** Anotaciones de Swagger concisas, una línea por respuesta, y pocas peticiones en Postman.
- **Acciones sobre el repositorio.** Rechacé comandos de git que consultaban el repositorio remoto. La IA solo podía revisar el estado local.

### Cómo verifiqué que el código es correcto

No me quedé con que «las pruebas pasan»:

1. **Pruebas desde la spec.** Cada prueba sale de un requisito o criterio de la spec. En la mayoría de las tareas se escribió antes que el código y se comprobó primero que fallara.
2. **Errores deliberados.** En copias del código se introdujeron errores a propósito, como ignorar el orden de la cola, no detener los intentos al comenzar la atención o que el alta no libere el box, para confirmar que alguna prueba fallaba. Cuando un error no se detectaba, se agregó la prueba que faltaba.
3. **Ejecución real.** Además de las pruebas, se ejecutó el sistema completo con el simulador: carga del día, caídas de camas, respuestas perdidas y reinicios del servicio. Los resultados se compararon con `GET /estado` del simulador.
4. **Prueba propia.** Probé el sistema yo mismo contra la base de datos y revisé cada hito antes de integrarlo.
5. **Revisión final desde cero.** Se copió el repositorio sin archivos generados y se compiló y probó todo desde ahí: 327 pruebas del servicio y 27 del simulador.

### Las reglas que le puse a la IA

| Regla | Por qué |
|---|---|
| **Yo hago todos los commits, ramas, merges y subidas a GitHub.** La IA deja los archivos listos y sugiere un mensaje | El historial del repositorio es mío, y nada se integra sin que lo revise |
| **Una tarea, o un hito, a la vez, con mi aprobación** antes de seguir | Entender cada parte antes de construir encima |
| **No asumir:** ante una decisión nueva, detenerse y preguntar con opciones, datos y una recomendación | Una suposición equivocada cuesta una frase en la spec y una reescritura en el código |
| **La prueba sale de la spec, no del código** | Que la prueba diga lo que pide el requisito, no lo que hace el código |
| **No modificar los archivos entregados** (`05_urgencia/`) | Son la referencia contra la que se comprueba todo |
| **Seguridad:** sin datos personales en servicios externos, la contraseña fuera del repositorio y probar en puertos aparte sin tocar mis contenedores | Trabajar sobre mi computador sin efectos que yo no haya pedido |

## Respuesta a la pregunta de defensa

**¿Qué pasa si camas cae dos horas en un turno de noche?**

> Borrador para que Alonso lo revise y lo reescriba con sus palabras.

- **La urgencia sigue funcionando.** Los eventos se reciben, la cola se ordena y las alertas salen. Pedir box solo guarda una solicitud: la llamada a camas la hace otro proceso.
- **Nadie se pierde.** Quien pide box hace hasta 3 intentos (máximo 10,5 s). Si camas no responde, queda **pendiente de box**, sigue en la cola y se emite una sola alerta. Todo queda en la base: si el servicio se reinicia en medio de la caída, retoma donde estaba.
- **Camas no se satura.** Las personas pendientes comparten una pausa que crece de 5 a 60 s. Tras cada pausa se prueba solo con la primera de la cola. En dos horas son unas 120 llamadas, no miles.
- **Cuando camas vuelve,** la pausa regresa a 5 s y los boxes se asignan en el orden vigente de la cola, que pudo cambiar durante la caída por escalamientos. Se asigna según haya boxes libres.
- **Sin duplicados.** Cada solicitud usa siempre la misma clave. Si camas asignó pero la respuesta se perdió, el reintento recibe el mismo box. Si la persona comenzó su atención en otro box, se libera el que se le había asignado.
- **Se puede explicar después.** Cada intento queda en el log y en `GET /metricas`, y cada cambio en `GET /personas/{id}/registro`.

La prueba `CaidaDeCamasTest` simula exactamente este caso (CA9): 6 personas y dos horas de caída con un reloj simulado. Al final, nadie se perdió y los boxes se asignaron en orden y sin repetirse.
