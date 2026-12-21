# Urgencia: quién sigue y a quién se le pasó el tiempo — Especificación

> **Estado:** aprobada el 17-12-2026.
> Este documento describe qué hace el sistema y por qué. Las decisiones técnicas van en `plan.md`.

## 1. Problema

El jefe de turno de una urgencia ficticia revisa una pizarra y se entera de los atrasos cuando ya ocurrieron. Además, el sistema que asigna boxes responde lento y a veces se cae, por lo que una persona puede quedar sin box sin que nadie lo note.

## 2. Objetivos

- Saber en todo momento quién debería ser atendido a continuación y por qué.
- Avisar cuando alguien excede su tiempo objetivo o la sala se satura.
- Asignar box sin duplicar asignaciones ni perder personas, aunque el sistema de camas falle.
- Poder explicar después cada cambio: qué pasó, cuándo y por qué motivo.

## 3. Fuera de alcance

- Interfaz gráfica, autenticación y sistema de camas real.
- Autorización por roles: sin autenticación no se sabe quién hace cada pedido.
- Uso clínico: los datos y los tiempos objetivo son ficticios.
- Personas que se retiran sin ser atendidas: ningún evento del enunciado lo representa.

## 4. Usuarios e historias

| Historia | Como… | Quiero… |
|---|---|---|
| H1 | jefe de turno | ver la cola ordenada y quién ya excedió su tiempo objetivo |
| H2 | sistema de triage | enviar eventos sin duplicar efectos si llegan repetidos |
| H3 | jefe de turno | que quien espera demasiado suba de prioridad y quede registrado por qué |
| H4 | jefe de turno | pedir box para la siguiente persona sin que se asigne dos veces |
| H5 | jefe de turno | recibir una alerta cuando hay demasiadas personas esperando |

## 5. Conceptos

- **Espera:** tiempo desde el triage hasta el inicio de atención. Tener un box asignado no la termina. Se muestra y se compara en minutos completos. *(Decisión D29)*
- **Categoría original:** la que asignó el triage, de C1 (más grave) a C5 (menos grave).
- **Categoría efectiva:** la original, o una más grave si hubo escalamiento. Ordena la cola y cuenta para la saturación.
- **Instante de evaluación:** momento para el que se calculan la cola y las esperas. Se puede indicar, de modo que un mismo conjunto de eventos dé siempre el mismo resultado, pero no puede ser anterior al último evento aceptado. *(Decisión D28)*

### Estados de una persona

| Estado | Evento que lleva a él | Desde |
|---|---|---|
| Llegó | `llegada` | sin registro |
| En espera | `triage` | Llegó |
| En atención | `inicio_atencion` | En espera |
| Egresada | `alta` u `hospitalizacion` | En atención |

Mientras está **en espera**, la persona tiene además una situación de box: *sin solicitar*, *solicitando*, *pendiente de box* o *box asignado*. En los cuatro casos sigue en la cola.

## 6. Requisitos funcionales

### Eventos (R1)

- **FR1.** Aceptar `llegada`, `triage` (con categoría 1 a 5), `inicio_atencion` (con box), `alta` y `hospitalizacion`. Todos traen `event_id`, `paciente_id` y `fecha_hora`.
- **FR2.** Rechazar, con su motivo, un evento de tipo desconocido, con datos faltantes o con valores inválidos. Ignorar los campos que no necesita. *(Decisión D31)*
- **FR3.** Un `event_id` ya recibido no tiene efecto y se informa como duplicado, aunque la primera vez haya sido rechazado; en ese caso se indica el motivo original. Si llega con datos distintos, se rechaza. *(Decisiones D10 y D33)*
- **FR4.** Rechazar todo evento que no corresponda a una transición de la tabla de estados, sin cambiar el estado de la persona. El rechazo se puede consultar con su motivo.
- **FR5.** Un rechazo no bloquea a la persona: sus eventos válidos posteriores se procesan normalmente. Una persona egresada no puede volver a ingresar en esta versión. *(Decisión D11)*
- **FR6.** Si un `inicio_atencion` indica un box que figura ocupado, o distinto del asignado, aceptarlo y registrar una advertencia. *(Decisión D4)*
- **FR28.** Aceptar eventos de personas distintas aunque lleguen con las horas desordenadas. Para una misma persona, rechazar el evento cuya hora sea anterior a la de su último evento aceptado. *(Decisión D6)*

### Cola y tiempos (R2, R3, R4)

- **FR7.** Los tiempos objetivo, en minutos, son C1: 0, C2: 10, C3: 60, C4: 120 y C5: 240. Son configurables.
- **FR8.** La cola contiene a todas las personas en espera. Se ordena por categoría efectiva, de menor a mayor, y luego por tiempo de espera, de mayor a menor. Los empates se resuelven, en este orden, por: categoría original más grave, llegada más temprana a la urgencia y orden en que se registró el triage. *(Decisiones D15 y D16)*
- **FR9.** Cada persona de la cola muestra: categoría original y efectiva, hora de llegada y de triage, minutos de espera, si excedió su objetivo, si fue escalada y por qué, y su situación de box. *(Decisión D32)*
- **FR10.** Quien tiene categoría original C3, C4 o C5 y espera **más** del doble de su objetivo sube una categoría, una sola vez. Esperar exactamente el doble no escala.
- **FR11.** El motivo del escalamiento sigue este formato: `escalada de C4 a C3: espera 245 min > 2 x 120 min`.
- **FR12.** Emitir una sola alerta por persona cuando excede el tiempo objetivo de su categoría original. *(Decisión D8)*
- **FR29.** Detectar atrasos y escalamientos también de forma periódica, aunque no lleguen eventos. *(Decisión D7)*

### Asignación de box (R5, R6)

- **FR13.** El jefe de turno inicia la asignación pidiendo box para la siguiente persona: la primera de la cola con box *sin solicitar*. Quien ya tiene box sigue en la cola, marcado, hasta su `inicio_atencion`. *(Decisiones D2 y D9)*
- **FR35.** El pedido indica a qué persona corresponde. Si ya tenía una solicitud, devolver esa misma sin crear otra. Si no es la siguiente, no asignar e informar quién sigue. *(Decisión D21)*
- **FR14.** Cada intento espera como máximo 3 segundos. Ante una falla o demora se reintenta hasta 2 veces: 3 intentos en total.
- **FR15.** Todos los intentos para una persona usan la misma clave de idempotencia, incluidos los posteriores a quedar pendiente.
- **FR16.** Una persona nunca tiene más de un box asignado, y un box nunca está asignado por el sistema de camas a dos personas a la vez.
- **FR17.** Agotados los intentos, la persona queda *pendiente de box*, se emite una sola alerta por persona y conserva su lugar en la cola. *(Decisión D25)*
- **FR18.** El sistema sigue reintentando por las personas pendientes, con pausas cada vez mayores hasta un máximo, y respeta el orden vigente de la cola. *(Decisión D3)*
- **FR19.** Una asignación lenta o fallida no impide recibir eventos ni consultar la cola.
- **FR20.** Al egresar una persona, liberar el box que le asignó el sistema de camas. *(Decisión D5)*
- **FR30.** Si la atención comienza mientras se pide box, detener los reintentos. Si el sistema de camas alcanzó a asignar un box distinto al de la atención, liberarlo. *(Decisión D12)*
- **FR33.** Al pedir box, responder de inmediato con la persona elegida y avisar el resultado en vivo cuando se conozca: box asignado o pendiente. *(Decisión D19)*
- **FR34.** Atender las solicitudes de box de a una, según el orden vigente de la cola. Si una queda pendiente, continuar con la siguiente en vez de bloquear a las demás. *(Decisión D20)*
- **FR31.** Si no hay boxes libres, dejar a la persona *pendiente de box* con un motivo distinto a «no responde» y sin gastar los reintentos inmediatos. *(Decisión D14)*

### Saturación (R7)

- **FR21.** Emitir una alerta si hay 5 o más personas en espera con categoría efectiva C3. Se evalúa después de cada evento aceptado, con la hora más reciente ya procesada: un evento atrasado no hace retroceder el reloj. *(Decisiones D1 y D6)*
- **FR22.** Deben pasar al menos 60 minutos entre dos alertas de saturación. Las 5 personas y los 60 minutos son configurables. *(Decisión D34)*

### Entrega de alertas

- **FR32.** Guardar todas las alertas para consultarlas en cualquier momento y, además, avisar cada una en vivo a quien esté conectado. Perder la conexión no pierde alertas. *(Decisión D17)*

### Sistema de camas simulado

- **FR23.** Cumplir el contrato entregado: asignar por persona y clave, demorar entre 0 y 6 segundos, fallar 1 de cada 5 veces y listar las asignaciones. Una clave ya vista devuelve el mismo box, incluso después de reiniciar el simulador. El box se asigna al recibir la petición, aunque la respuesta demore; una falla no asigna nada. *(Decisiones D18 y D22)*
- **FR24.** Aceptar una semilla para repetir la secuencia de fallas y un modo rápido con esperas divididas por 10.
- **FR25.** Tener 8 boxes, cantidad configurable, y permitir liberarlos por la clave de la persona. Repetir una liberación no tiene efecto, y una clave liberada ya no puede volver a asignar. Liberar puede demorar o fallar igual que asignar. Es una extensión propia, porque el contrato no define capacidad ni liberación. *(Decisiones D5 y D23)*

### Trazabilidad y métricas

- **FR26.** Registrar cada cambio de estado, escalamiento, rechazo, advertencia y cambio de situación de box, con fecha y motivo.
- **FR27.** Informar métricas de intentos, reintentos, fallas, demoras excedidas, personas pendientes y personas que excedieron su objetivo.
- **FR38.** Dejar en el log cada resultado importante (eventos, alertas, intentos con camas y errores), con su nivel de gravedad y los identificadores necesarios para seguir un caso completo. *(Decisión D27)*

### Seguridad básica

- **FR36.** Rechazar códigos de evento, persona o box con más de 50 caracteres o con algo distinto de letras, números y guiones, y peticiones de tamaño excesivo. *(Decisión D26)*
- **FR37.** Escribir en los logs solo identificadores y resultados, y no mostrar detalles internos en las respuestas de error. *(Decisión D26)*

## 7. Restricciones

- Los datos son 100 % ficticios. La fecha de referencia es el 16-12-2026.
- Las horas sin zona se interpretan como hora de Chile continental, configurable, y se aceptan horas con zona. Si el cambio de hora hace que una hora ocurra dos veces, se usa la primera; si hace que no exista, se corre a la hora válida siguiente. *(Decisiones D24 y D30)*
- Las pruebas deben dar el mismo resultado en cada ejecución.
- El estado y las solicitudes pendientes deben sobrevivir a un reinicio del servicio. *(Decisión D13)*

## 8. Criterios de éxito

| Criterio | Resultado esperado | Requisitos |
|---|---|---|
| CA1 | A las 11:05, entre PAC-101 a PAC-104, el orden es PAC-103, PAC-104, PAC-101, PAC-102 | FR8, FR10 |
| CA2 | PAC-104, con 245 min en C4, figura como C3 y con su motivo | FR10, FR11 |
| CA3 | Enviar un evento dos veces deja el mismo estado final que enviarlo una vez | FR3 |
| CA4 | Un alta antes del triage se rechaza y queda informada | FR4, FR5 |
| CA5 | Una asignación que falla dos veces y luego funciona deja un solo box asignado | FR14, FR15, FR16 |
| CA6 | Si el sistema de camas no responde, la persona queda pendiente de box y en la cola | FR17 |
| CA7 | Hasta las 12:00: 161 eventos, 5 duplicados, los rechazos EV-9001, EV-9003, EV-9004 y EV-0111, y la cola entregada de 25 personas | FR3, FR4, FR8, FR10 |
| CA8 | El día completo emite exactamente las 11 alertas de saturación entregadas | FR21, FR22 |
| CA9 | Tras dos horas de caída del sistema de camas no se perdió a nadie y las personas pendientes reciben box en el orden vigente de la cola, según haya boxes libres | FR15, FR16, FR18 |

CA1 a CA6 vienen del enunciado, CA7 y CA8 de los ejemplos entregados y CA9 de la pregunta de defensa.

## 9. Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| D1 | La saturación se evalúa al procesar cada evento | Reproduce las 11 alertas esperadas; evaluar cada minuto no lo hace |
| D2 | El jefe de turno inicia la asignación | Conserva el control de a quién llamar |
| D3 | Las personas pendientes se reintentan en segundo plano con la misma clave | Permite recuperarse de una caída larga sin intervención |
| D4 | Un box en conflicto genera advertencia, no rechazo | El evento informa algo que ya ocurrió, y rechazarlo contradice la cola esperada |
| D5 | El simulador tiene 8 boxes y permite liberarlos | Es más realista y coincide con los boxes de los datos |
| D6 | Se toleran horas desordenadas entre personas, pero no dentro de una misma persona | LEEME pide un motor tolerante; dentro de una misma persona daría esperas negativas o incoherentes |
| D7 | Los atrasos y escalamientos se revisan también de forma periódica | Sin eventos nuevos, el jefe de turno se enteraría tarde |
| D8 | Hay una sola alerta de tiempo excedido por persona, contra su categoría original | Evita repetir avisos por el mismo atraso |
| D9 | Quien tiene box asignado sigue en la cola hasta su `inicio_atencion` | R2 mide la espera hasta ese momento |
| D10 | Reenviar un evento rechazado cuenta como duplicado | Un `event_id` tiene un solo resultado; para corregir se usa otro |
| D11 | Una persona egresada no puede volver a ingresar | Hay una clave por persona, lo que supone una sola visita |
| D12 | Si la atención comienza antes, se detienen los reintentos y se libera el box sobrante | Evita dejar un box ocupado sin nadie |
| D13 | El estado sobrevive a un reinicio | Un reinicio durante una caída perdería a las personas pendientes |
| D14 | «No hay boxes libres» se distingue de «no responde» | Son problemas distintos, y reintentar de inmediato no libera un box |
| D15 | Con igual categoría e igual espera, va primero quien llegó antes, después de aplicar D16 | R3 no lo define; quien llegó antes lleva más tiempo en la urgencia |
| D16 | Antes de la llegada se compara la categoría original, y como último recurso el orden de registro del triage | La categoría original es el único juicio clínico disponible, y el orden de registro nunca empata |
| D17 | Las alertas se consultan en una lista y también llegan en vivo | Con solo una lista, el jefe de turno dependería de acordarse de mirar |
| D18 | El simulador recuerda sus asignaciones aunque se reinicie | Si las olvidara, tras una caída podría entregar un box en uso |
| D19 | Pedir box responde de inmediato y el resultado llega después, en vivo | Una solicitud tarda 4,4 s en promedio y cerca del 22% queda pendiente, así que su resultado siempre llega después |
| D20 | Las solicitudes de box se atienden de a una y por prioridad | En paralelo, alguien menos grave podría quedarse con el último box |
| D21 | El jefe de turno indica para quién pide box | Un pedido repetido no toma a otra persona, y si la cola cambió mientras miraba, se entera |
| D22 | Una respuesta lenta del simulador asigna el box igual | Es lo habitual en sistemas reales y pone a prueba la clave: sin ella, el 45% de las solicitudes tendría más de un box |
| D23 | Un box se libera por la clave de la persona | Por número de box, una liberación repetida podría quitarle el box a otra persona |
| D24 | Las horas sin zona son de Chile continental | Es lo más probable en una urgencia chilena, y evita esperas erradas la noche del cambio de hora |
| D25 | Hay una sola alerta por persona pendiente de box | En una caída de dos horas, una por cada intento daría más de 100 alertas repetidas |
| D26 | Se incluye seguridad básica: acceso solo local, entradas acotadas, logs sin datos de más y contraseña fuera del repositorio | Son buenas prácticas de bajo costo, aunque el enunciado no las pida |
| D27 | El log permite seguir un caso de principio a fin por sus identificadores | El historial explica qué pasó con una persona; el log, cómo está funcionando el sistema |
| D28 | No se puede consultar la cola en un instante anterior al último evento aceptado | Se guarda el estado actual. Con los datos hasta las 12:00, la cola de las 09:00 mostraría 25 personas en vez de 15 |
| D29 | La espera usa minutos completos, y el orden usa la hora exacta | Evita motivos contradictorios, como «espera 120 min > 2 x 60 min» |
| D30 | Una hora que no existió por el cambio de hora se corre a la hora válida siguiente | Revisada al agregar los relojes (T15): se prefiere no perder el evento. Reemplaza el rechazo aprobado antes |
| D31 | Se ignoran los campos que el evento no necesita, y la categoría debe ser un número entero | El otro sistema puede agregar campos sin romper nada, y los datos entregados traen la categoría como número |
| D32 | La cola muestra la hora de llegada y la de triage | La de triage permite comprobar la espera, y la de llegada explica los empates. Solo con la de llegada, la espera parecería mal calculada |
| D33 | Un `event_id` ya recibido, pero con datos distintos, se rechaza con un motivo propio | Informarlo como duplicado ocultaría que un evento se perdió. No ocurre en los datos |
| D34 | Las 5 personas y los 60 minutos de la saturación se pueden configurar | Dependen del tamaño de cada urgencia, igual que los tiempos objetivo |
| D35 | La alerta de saturación indica los códigos de las personas en C3 | La cola cambia, y así queda constancia de quiénes esperaban en ese momento |
| D36 | El comando de carga es una tarea de Gradle: `./gradlew cargarEventos` | No exige construir otro programa, y llama a la API igual que lo haría el sistema de triage |
| D37 | `--hasta` se escribe como fecha y hora, igual que `GET /cola?en=` | Una sola forma de escribir instantes en todo el sistema |
| D38 | Se rechaza un evento con hora muy en el futuro (`FECHA_HORA_FUTURA`): más de 5 minutos después de la hora real en operación, o más de 24 horas después del último evento aceptado en la demo. Ambos márgenes son configurables | Adelantaría la hora de la cola y todos figurarían atrasados. Los datos entregados no lo activan |
| D39 | Por defecto, las esperas se miden con el reloj de los eventos; en operación se configura la hora real | Los datos son del 16-12-2026: con la hora real, todas las personas figurarían con días de espera |
| D40 | La alerta de tiempo excedido lleva la hora en que se detectó | Es cuando el jefe de turno pudo enterarse, y la lista de alertas queda en orden |
| D41 | En el hito 2 se advierte el box ocupado por otra persona en atención; el box distinto del asignado se advierte con las solicitudes de box (T28) | El box asignado no existe hasta el hito 5 |
| D42 | Los avisos en vivo salen de una tabla propia de avisos, escrita en la misma transacción que la alerta. Cada aviso tiene un número correlativo que la conexión usa para retomar | En el hito 5 también se avisa el resultado de cada solicitud de box, que no es una alerta |
| D43 | Pedir el registro de una persona sin ninguna entrada responde 404 `PERSONA_NO_ENCONTRADA` | Distingue un código mal escrito de una persona sin cambios |
| D44 | Quien se conecta por primera vez recibe solo los avisos nuevos; al reconectar con `Last-Event-ID` recibe los que se perdió | Las alertas anteriores ya están en la lista, y así una conexión nueva no recibe decenas de avisos viejos |
| D45 | La conexión en vivo envía un latido cada 15 segundos, configurable | Detecta conexiones muertas y evita que un intermediario corte una conexión sin avisos |
| D46 | El simulador se organiza en forma simple: controlador, servicio y archivo, sin puertos | Es un programa de prueba pequeño; sus reglas igual se prueban sin Spring |
| D47 | Cada llamada al simulador falla con probabilidad de 20%, y la demora es al azar entre 0 y 6 segundos. Ambas salen de la misma semilla | Las fallas pueden repetirse seguidas, que es lo que pone a prueba los reintentos, y la semilla repite la secuencia (FR24) |
| D48 | La demora se aplica a toda respuesta, también al 503 | Un sistema que falla suele estar lento, y así el tiempo máximo del conector se prueba también con fallas |
| D49 | Las pruebas fijan una secuencia exacta al iniciar el simulador, con los pasos `EXITO`, `FALLA` y `LENTA` (demora máxima y éxito). Terminada la secuencia, sigue el azar | No agrega un endpoint sin protección que cambie el comportamiento |
| D50 | `POST /liberar` responde siempre 200 y anula la clave, aunque nunca se haya asignado. Una asignación con clave anulada responde 409 `CLAVE_LIBERADA` | Cierra la carrera en que la liberación llega antes que una asignación lenta (FR30) |
| D51 | El simulador entrega el box libre de menor número | Es predecible en pruebas y logs |
| D52 | Una clave usada por otra persona responde 422 `CLAVE_DE_OTRA_PERSONA`. El simulador no impide que una persona tenga dos boxes con claves distintas | Como un sistema real ingenuo: así `GET /estado` puede mostrar si el conector duplicó (FR16) |
| D53 | El simulador guarda todo su estado en un archivo JSON que reemplaza de una vez en cada cambio | Nunca queda un archivo a medio escribir |
| D54 | Dentro de los 3 intentos solo se reintenta la falla 503, la demora y la falta de conexión. `SIN_BOXES`, `CLAVE_LIBERADA` o una respuesta inesperada terminan los intentos de inmediato | Reintentar no libera un box (FR31) ni arregla una petición que camas no acepta |
| D55 | Una persona pendiente recibe también 3 intentos en cada pasada | Con 1 de cada 5 llamadas fallando al azar, un solo intento reiniciaría la pausa aunque camas funcione |
| D56 | Una pasada recorre las solicitudes nuevas y pendientes en el orden de la cola y se detiene en la primera persona sin box. Las nuevas que quedan detrás pasan a pendientes sin intentar, cada una con su alerta | Nadie menos urgente recibe box antes que una persona pendiente, y camas no recibe llamadas de más durante una caída |
| D57 | Una persona pendiente por falta de boxes se reintenta apenas se libera un box del sistema, y si no, con la pausa compartida | Reacciona al instante cuando el propio sistema libera un box |
| D58 | Un box asignado se avisa en vivo como `BOX_ASIGNADO`, sin ser alerta. Quedar pendiente es la alerta `PENDIENTE_BOX`, una por persona, con el motivo en el detalle | La lista de alertas sigue mostrando solo problemas |
| D59 | La cola muestra en cada persona su `solicitud_box`: situación y box, o `null` si no la tiene | Quien ya pidió box sigue en la cola, marcado (FR13) |
| D60 | Si la atención comienza durante una solicitud, se detienen los reintentos. Terminada la llamada en curso, se consulta `GET /estado`: un box distinto se libera, el mismo se conserva y sin box igual se libera la clave para anularla | Nunca se libera el box que la persona está usando, y una llamada atrasada no puede asignar (D50) |
| D61 | Las pruebas del conector usan un servidor HTTP mínimo del JDK | Prueba HTTP y tiempos reales sin agregar dependencias |
| D62 | Cada llamada a camas queda en la tabla `intento_camas`, y las métricas se calculan desde ahí | Son exactas, se pueden auditar e incluyen las liberaciones |
| D63 | `GET /asignaciones` lista todas las solicitudes con su situación, con filtro opcional por situación | Permite seguir la recuperación de una caída |
| D64 | `urgencia.camas.rapido` divide por 10 el tiempo máximo y todas las pausas del conector | Coincide con el modo rápido del simulador |
| D65 | Las liberaciones esperan la pausa compartida solo si camas no responde; si la pausa es por falta de boxes, se liberan de inmediato | Sin esto, D57 no se cumple: el box liberado esperaría la pausa. Surgió al probar T27; aprobada por Alonso |
| D66 | En Compose, la base se publica solo en 127.0.0.1 del computador; nunca hacia la red | Permite conectarse con un cliente gráfico; corrige la verificación original de T31 y H1 |
| D67 | Dentro de los contenedores los programas escuchan en todas las interfaces, pero Compose publica sus puertos solo en 127.0.0.1 | Dentro de Docker, 127.0.0.1 es el propio contenedor: sin esto, ni el otro programa ni el computador podrían llegar. H1 se cumple en la publicación |
| D68 | Las imágenes se compilan dentro de Docker, en dos etapas | Quien evalúa solo necesita Docker, no Java |
| D69 | Los eventos se cargan con un servicio `cargador` de Compose, bajo un perfil, que usa la imagen del servicio | Cargar el día no requiere Java en el computador |
| D70 | Ambos programas publican su documentación en `/swagger-ui.html` con springdoc | Completa J12; usa las anotaciones que ya existen |

## 10. Preguntas abiertas

Si aparece una durante el plan o la construcción, se registra aquí y se decide antes de continuar.

| Pregunta | Se decide en |
|---|---|
| Ninguna por ahora | — |
