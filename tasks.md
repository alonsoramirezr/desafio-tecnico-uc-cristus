# Urgencia: quién sigue y a quién se le pasó el tiempo — Tareas

> **Estado:** aprobado el 17-12-2026. La siguiente tarea es la primera sin marcar.
> Cada tarea cita los requisitos (FR) y criterios (CA) de [`spec.md`](spec.md) que cumple y las decisiones de [`plan.md`](plan.md) en que se apoya.

## Cómo trabajamos

1. Se hace una tarea a la vez, en orden y en conjunto: Alonso dirige y decide, y Claude escribe el código.
2. Primero se escribe la prueba a partir de la spec y después el código.
3. Una tarea termina cuando su verificación pasa, se releyó el requisito que cumple y el código sigue las convenciones de la sección 12 de `plan.md`.
4. Si aparece una decisión nueva, se detiene la tarea, Alonso decide y se actualiza `spec.md` o `plan.md` antes de seguir.
5. Alonso revisa y aprueba cada tarea antes de pasar a la siguiente.
6. Cada tarea aprobada es un commit. Alonso hace los commits y maneja las ramas, los merges y las subidas.

🧭 marca las piezas centrales para la defensa: Alonso define su lógica antes de que se escriban.

## Hito 0: proyecto base

- [x] **T1.** Crear el proyecto Gradle con sus dos programas, el *wrapper* y `.gitignore`. — B1, B2, B4, B5, G4, G5, A0, I4
  - *Verificación:* `./gradlew build` termina bien, falla si el formato no se cumple y ambos programas inician.
- [x] **T2.** Configurar GitHub Actions. — F5
  - *Verificación:* el archivo ejecuta `./gradlew build`; se confirma en GitHub cuando Alonso suba los cambios.

## Hito 1: la urgencia funcionando, en memoria

Se divide en 5 slices. Cada uno entrega una capacidad completa, desde la llamada HTTP hasta la respuesta, y se puede probar al terminar. El estado vive en memoria y se pierde al reiniciar; el hito 2 lo reemplaza por PostgreSQL.

### S1. Ver quién espera

Al terminar: registrar llegadas y triages, y consultar la cola.

- [x] **T3.** Modelar eventos, estados, personas y tiempos objetivo. — FR1, FR7, B3, I3, I5, J5, J6, J7
  - *Verificación:* una prueba falla si el dominio usa Spring, JPA o la hora del sistema.
- [x] **T4.** Validar los datos de un evento e interpretar su hora. — FR2, D24, E3, FR36, H2
  - *Verificación:* casos sin campos, con tipo o categoría inválidos, con zona, en la noche del cambio de hora y con códigos demasiado largos o con caracteres extraños.
- [x] **T7a.** 🧭 Registrar llegada y triage en memoria, y ordenar la cola por categoría y espera, con sus desempates. — FR8, D15, D16
  - *Verificación:* el orden y los empates de los datos. Los demás eventos se rechazan con el motivo «todavía no disponible» hasta S2.
- [x] **T16.** `POST /eventos`: aceptar o rechazar. — FR1, FR2, FR4, A1, A2, FR36, FR37, H2, H3, FR38, I1, I2
  - *Verificación:* 201 y 422 con su motivo; una petición enorme se rechaza y un error interno no muestra detalles. El log incluye los identificadores y el resultado.
- [x] **T8.** `GET /cola`, con la información de cada persona. — FR8, FR9
  - *Verificación:* minutos de espera y exceso en un instante dado con `?en=`.

### S2. Confiar en los eventos

Al terminar: completar una atención, ignorar repetidos y consultar por qué se rechazó un evento.

- [x] **T5.** Aplicar la tabla de estados completa y rechazar lo que no corresponde. — FR4, FR5, FR28, CA4
  - *Verificación:* todas las combinaciones de estado y evento; horas desordenadas entre personas y dentro de una misma.
- [x] **T5b.** Ignorar eventos repetidos y responder 200. — FR3, A2, CA3
  - *Verificación:* el mismo evento dos veces deja igual estado, también si la primera vez fue rechazado.
- [x] **T17a.** `GET /rechazos`. — FR4
  - *Verificación:* CA4 por HTTP: un alta sin triage queda informada con su motivo.

### S3. Subir a quien espera demasiado

Al terminar: ver en la cola a las personas escaladas y por qué.

- [x] **T6.** 🧭 Calcular la categoría efectiva y el motivo del escalamiento. — FR10, FR11, CA2
  - *Verificación:* doble exacto, un minuto más, C1 y C2 sin escalar, y una sola subida aunque siga esperando.
- [x] **T7b.** 🧭 Ordenar la cola por categoría efectiva y mostrar el escalamiento. — FR8, FR9, D16, CA1
  - *Verificación:* CA1 y CA2 por HTTP, y el caso C2 contra C3 escalada.

### S4. Avisar la saturación

Al terminar: consultar la alerta cuando hay 5 o más personas en C3.

- [x] **T9.** Decidir cuándo hay alerta de saturación. — FR21, FR22, G1
  - *Verificación:* 4 y 5 personas, 59 y 60 minutos, y un evento atrasado.
- [x] **T17b.** `GET /alertas`, con filtro por tipo. — FR32
  - *Verificación:* la quinta persona en C3 genera una alerta visible por HTTP.

### S5. Cargar el día completo

Al terminar: cargar las 12 horas con un comando y comparar con lo esperado.

- [x] **T10.** Procesar el día completo en memoria con los archivos entregados. — FR3, CA7, CA8, F4
  - *Verificación:* cola de las 12:00, 5 duplicados, 4 rechazos y 11 alertas.
- [x] **T19.** Comando que carga `eventos.jsonl` por la API, con `--hasta`. — A4, CA7, CA8
  - *Verificación:* muestra 298 aceptados, 9 duplicados y 4 rechazados; repetirlo da 311 duplicados.

## Hito 2: guardar el estado

Reemplaza la memoria por PostgreSQL. Las pruebas del hito 1 deben seguir pasando sin cambiar las reglas.

- [x] **T11.** Crear las tablas con Flyway y las pruebas con PostgreSQL en contenedor. — C1, C2, C3, F1
  - *Verificación:* las tablas se crean desde cero y la base rechaza un `event_id` repetido.
- [x] **T12.** Procesar un evento en una sola transacción, con su historial. — FR3, FR26, C4, CA3
  - *Verificación:* el mismo evento dos veces, seguido y en simultáneo, deja igual estado; un error a mitad no guarda nada.
- [x] **T13.** Registrar advertencias por boxes en conflicto. — FR6
  - *Verificación:* box ocupado se acepta con advertencia. El box distinto del asignado pasa a T28 (D41).
- [x] **T14.** Guardar alertas de tiempo excedido y saturación, y el registro de escalamientos. — FR12, FR21, FR22, FR26
  - *Verificación:* una alerta por persona y las 11 de saturación, ahora desde la base.
- [x] **T15.** Agregar los dos relojes y la revisión cada 30 segundos. — FR29, E1, E2
  - *Antes de programar:* decidir qué hacer con eventos muy en el futuro y revisar el rechazo de horas que no existieron (D30).
  - *Verificación:* sin eventos nuevos, al avanzar el reloj aparecen la alerta y el escalamiento.

## Hito 3: historial y avisos en vivo

- [x] **T17c.** `GET /personas/{id}/registro`. — FR26
  - *Verificación:* muestra todos los cambios de PAC-104, con su escalamiento.
- [x] **T18.** Avisos en vivo. — FR32, A3, G3
  - *Verificación:* una alerta llega a quien está conectado y, al reconectar, se recuperan los avisos perdidos.

## Hito 4: simulador de camas

- [x] **T20.** `POST /asignar` y `GET /estado`, con memoria de claves que sobrevive a un reinicio. — FR23, D18
  - *Verificación:* la misma clave devuelve el mismo box, también en simultáneo y tras reiniciar.
- [x] **T21.** Demoras, fallas, semilla, secuencia fija y modo rápido. — FR23, FR24, D22, D-5
  - *Verificación:* la misma semilla repite la secuencia, y una respuesta lenta deja el box asignado.
- [x] **T22.** `POST /liberar` y cantidad de boxes configurable. — FR25, D23, D-6
  - *Verificación:* liberar dos veces no afecta a otra persona, una clave liberada no asigna y sin boxes responde 409.

## Hito 5: asignación de box

- [x] **T23.** Conector que espera 3 segundos en total y distingue cada respuesta. — FR14, FR31
  - *Verificación:* box, 503, demora, sin conexión y sin boxes.
- [x] **T24.** 🧭 Política de reintentos y pausas. — FR14, FR15, D-3, D-4, CA5
  - *Verificación:* falla, falla, éxito deja un solo box; se detiene si no hay boxes o si la atención comenzó.
- [x] **T25.** `POST /asignaciones` y `GET /asignaciones`. — FR13, FR33, FR35, A5, D-1
  - *Verificación:* 202, repetido 200 con la misma solicitud, y 409 con quién sigue.
- [x] **T26.** Procesador que atiende solicitudes de a una y por prioridad. — FR16, FR17, FR19, FR31, FR33, FR34, CA6, D-2, FR38
  - *Verificación:* CA6 con una sola alerta por persona; la cola y los eventos responden mientras camas demora. Filtrar el log por una persona muestra todos sus intentos.
- [x] **T27.** Recuperación de personas pendientes. — FR15, FR18, G2
  - *Verificación:* pausas de 5 a 60 segundos, orden de la cola y vuelta a 5 segundos cuando camas responde.
- [x] **T28.** Liberar boxes al egresar o si la atención comenzó en otro, y advertir el box distinto del asignado. — FR6, FR16, FR20, FR30, D41
  - *Verificación:* respuesta perdida con el mismo box y con otro; liberación con camas caído.
- [x] **T29.** Caída de dos horas y reinicio a mitad de una solicitud. — FR18, D13, CA9
  - *Verificación:* CA9 con reloj simulado, sin personas perdidas ni boxes duplicados.
- [x] **T30.** `GET /metricas`. — FR27, F2
  - *Verificación:* los números coinciden con un escenario conocido y se conservan tras reiniciar.

## Hito 6: entrega

- [x] **T31.** Docker Compose con la base y los dos programas. — F3, H1, H4
  - *Verificación:* un comando levanta todo, y se apaga y enciende camas sin afectar la cola; la base y los programas solo son accesibles desde este computador (D66 y D67).
- [x] **T32.** README: modelo de estados, decisiones, cómo ejecutar, uso de IA y respuesta de la defensa. — entregables del enunciado
  - *Verificación:* Alonso sigue las instrucciones y confirma que el relato es suyo.
- [x] **T33.** Revisión final desde una copia limpia del repositorio. — CA1 a CA9
  - *Verificación:* todas las pruebas pasan y cada FR tiene al menos una.
