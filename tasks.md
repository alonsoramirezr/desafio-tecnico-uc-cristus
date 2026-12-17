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
- [ ] **T2.** Configurar GitHub Actions. — F5
  - *Verificación:* el archivo ejecuta `./gradlew build`; se confirma en GitHub cuando Alonso suba los cambios.

## Hito 1: reglas de urgencia, sin base de datos

- [ ] **T3.** Modelar eventos, estados, personas y tiempos objetivo. — FR1, FR7, B3, I3, I5
  - *Verificación:* una prueba falla si el dominio usa Spring, JPA o la hora del sistema.
- [ ] **T4.** Validar los datos de un evento e interpretar su hora. — FR2, D24, E3, FR36, H2
  - *Verificación:* casos sin campos, con tipo o categoría inválidos, con zona, en la noche del cambio de hora y con códigos demasiado largos o con caracteres extraños.
- [ ] **T5.** Aplicar la tabla de estados y rechazar lo que no corresponde. — FR4, FR5, FR28, CA4
  - *Verificación:* todas las combinaciones de estado y evento; horas desordenadas entre personas y dentro de una misma.
- [ ] **T6.** 🧭 Calcular la categoría efectiva y el motivo del escalamiento. — FR10, FR11, CA2
  - *Verificación:* doble exacto, un minuto más, C1 y C2 sin escalar, y una sola subida aunque siga esperando.
- [ ] **T7.** 🧭 Ordenar la cola, con sus desempates. — FR8, CA1
  - *Verificación:* CA1, los empates de los datos y el caso C2 contra C3 escalada.
- [ ] **T8.** Armar la información de cada persona en la cola. — FR9
  - *Verificación:* minutos de espera, exceso y motivo en un instante dado.
- [ ] **T9.** Decidir cuándo hay alerta de saturación. — FR21, FR22, G1
  - *Verificación:* 4 y 5 personas, 59 y 60 minutos, y un evento atrasado.
- [ ] **T10.** Procesar el día completo en memoria con los archivos entregados. — FR3, CA7, CA8, F4
  - *Verificación:* cola de las 12:00, 5 duplicados, 4 rechazos y 11 alertas.

## Hito 2: guardar el estado

- [ ] **T11.** Crear las tablas con Flyway y las pruebas con PostgreSQL en contenedor. — C1, C2, C3, F1
  - *Verificación:* las tablas se crean desde cero y la base rechaza un `event_id` repetido.
- [ ] **T12.** Procesar un evento en una sola transacción, con su historial. — FR3, FR26, C4, CA3
  - *Verificación:* el mismo evento dos veces, seguido y en simultáneo, deja igual estado; un error a mitad no guarda nada.
- [ ] **T13.** Registrar advertencias por boxes en conflicto. — FR6
  - *Verificación:* box ocupado y box distinto del asignado se aceptan con advertencia.
- [ ] **T14.** Guardar alertas de tiempo excedido y saturación, y el registro de escalamientos. — FR12, FR21, FR22, FR26
  - *Verificación:* una alerta por persona y las 11 de saturación, ahora desde la base.
- [ ] **T15.** Agregar los dos relojes y la revisión cada 30 segundos. — FR29, E1, E2
  - *Verificación:* sin eventos nuevos, al avanzar el reloj aparecen la alerta y el escalamiento.

## Hito 3: API

- [ ] **T16.** `POST /eventos`. — FR1, FR2, FR3, FR4, A1, A2, FR36, FR37, H2, H3, FR38, I1, I2
  - *Verificación:* 201, 200 y 422 con su motivo; una petición enorme se rechaza y un error interno no muestra detalles. El log incluye los identificadores y el resultado.
- [ ] **T17.** Consultas: `GET /cola`, `/alertas`, `/rechazos` y `/personas/{id}/registro`. — FR4, FR8, FR9, FR26, FR32
  - *Verificación:* `GET /cola` a las 11:05 responde CA1 aunque se haya cargado el día completo.
- [ ] **T18.** Avisos en vivo. — FR32, A3, G3
  - *Verificación:* una alerta llega a quien está conectado y, al reconectar, se recuperan los avisos perdidos.
- [ ] **T19.** Comando que carga `eventos.jsonl`, con `--hasta`. — A4, CA7, CA8
  - *Verificación:* muestra 298 aceptados, 9 duplicados y 4 rechazados; repetirlo da 311 duplicados.

## Hito 4: simulador de camas

- [ ] **T20.** `POST /asignar` y `GET /estado`, con memoria de claves que sobrevive a un reinicio. — FR23, D18
  - *Verificación:* la misma clave devuelve el mismo box, también en simultáneo y tras reiniciar.
- [ ] **T21.** Demoras, fallas, semilla, secuencia fija y modo rápido. — FR23, FR24, D22, D-5
  - *Verificación:* la misma semilla repite la secuencia, y una respuesta lenta deja el box asignado.
- [ ] **T22.** `POST /liberar` y cantidad de boxes configurable. — FR25, D23, D-6
  - *Verificación:* liberar dos veces no afecta a otra persona, una clave liberada no asigna y sin boxes responde 409.

## Hito 5: asignación de box

- [ ] **T23.** Conector que espera 3 segundos en total y distingue cada respuesta. — FR14, FR31
  - *Verificación:* box, 503, demora, sin conexión y sin boxes.
- [ ] **T24.** 🧭 Política de reintentos y pausas. — FR14, FR15, D-3, D-4, CA5
  - *Verificación:* falla, falla, éxito deja un solo box; se detiene si no hay boxes o si la atención comenzó.
- [ ] **T25.** `POST /asignaciones` y `GET /asignaciones`. — FR13, FR33, FR35, A5, D-1
  - *Verificación:* 202, repetido 200 con la misma solicitud, y 409 con quién sigue.
- [ ] **T26.** Procesador que atiende solicitudes de a una y por prioridad. — FR16, FR17, FR19, FR31, FR33, FR34, CA6, D-2, FR38
  - *Verificación:* CA6 con una sola alerta por persona; la cola y los eventos responden mientras camas demora. Filtrar el log por una persona muestra todos sus intentos.
- [ ] **T27.** Recuperación de personas pendientes. — FR15, FR18, G2
  - *Verificación:* pausas de 5 a 60 segundos, orden de la cola y vuelta a 5 segundos cuando camas responde.
- [ ] **T28.** Liberar boxes al egresar o si la atención comenzó en otro. — FR16, FR20, FR30
  - *Verificación:* respuesta perdida con el mismo box y con otro; liberación con camas caído.
- [ ] **T29.** Caída de dos horas y reinicio a mitad de una solicitud. — FR18, D13, CA9
  - *Verificación:* CA9 con reloj simulado, sin personas perdidas ni boxes duplicados.
- [ ] **T30.** `GET /metricas`. — FR27, F2
  - *Verificación:* los números coinciden con un escenario conocido y se conservan tras reiniciar.

## Hito 6: entrega

- [ ] **T31.** Docker Compose con la base y los dos programas. — F3, H1, H4
  - *Verificación:* un comando levanta todo, y se apaga y enciende camas sin afectar la cola; la base no es accesible desde fuera de Docker.
- [ ] **T32.** README: modelo de estados, decisiones, cómo ejecutar, uso de IA y respuesta de la defensa. — entregables del enunciado
  - *Verificación:* Alonso sigue las instrucciones y confirma que el relato es suyo.
- [ ] **T33.** Revisión final desde una copia limpia del repositorio. — CA1 a CA9
  - *Verificación:* todas las pruebas pasan y cada FR tiene al menos una.
