# Slice 2: confiar en los eventos — Especificación

> **Estado:** aprobada el 19-12-2026.
> Detalla una parte de la [`spec.md`](../../spec.md) general. Si ambas se contradicen, se corrige antes de programar.

## Problema

Hoy nadie sale de la cola, porque los inicios de atención, altas y hospitalizaciones se rechazan. Además, un evento repetido se rechaza como si fuera un error, y un rechazo solo lo ve quien envió el evento.

## Objetivo

Completar una atención de principio a fin, reenviar un evento sin consecuencias y consultar qué se rechazó y por qué.

## Fuera de este slice

| Queda para | Qué |
|---|---|
| S3 | Escalamiento |
| S5 | Cargar el día completo con un comando |
| Hito 2 | Conservar los datos al reiniciar, historial de cada persona y advertencias por boxes en conflicto (T13) |

Hasta T13, un `inicio_atencion` con un box ocupado se acepta sin advertencia. En los datos ocurre 41 de 58 veces.

## Comportamiento

### Completar una atención

- **S2-1.** Aceptar un `inicio_atencion`, con box, de una persona *En espera*: pasa a *En atención* y sale de la cola. (FR1)
- **S2-2.** Aceptar un `alta` o una `hospitalizacion` de una persona *En atención*: pasa a *Egresada*. (FR1)
- **S2-3.** Rechazar con su motivo, sin cambiar nada, todo evento que no siga la tabla de estados. Una persona egresada no vuelve a ingresar. (FR4, FR5)
- **S2-4.** Rechazar un evento cuya hora sea anterior a la del último evento aceptado de la misma persona. La misma hora se acepta, y entre personas distintas el desorden también. (FR28)
- **S2-5.** Después de un rechazo, los eventos válidos de la persona se siguen aceptando. (FR5)

### Reconocer repetidos

- **S2-6.** Un evento repetido, con el mismo `event_id` y los mismos datos, no cambia nada y responde 200 con resultado `duplicado`. (FR3)
- **S2-7.** Esto se cumple aunque la primera vez se haya rechazado: un `event_id` tiene un solo resultado. (D10)
- **S2-8.** Rechazar con un motivo propio un `event_id` ya recibido, pero con datos distintos. (Q1)
- **S2-9.** Si el original fue rechazado, la respuesta al repetido lo indica, con su motivo. (Q2)

### Consultar los rechazos

- **S2-10.** Mostrar los eventos que recibieron un 422, con su motivo, en el orden en que llegaron y sin los valores inválidos. Un repetido no agrega otra línea. (FR4, Q3)

## Cómo sabremos que funciona

| # | Situación | Resultado |
|---|---|---|
| E1 | PAC-201 tiene llegada, triage, inicio de atención y alta | Los cuatro se aceptan, y sale de la cola al iniciar la atención |
| E2 | Alta de PAC-240 antes de su triage (EV-9001) | Rechazada e informada en la lista. Sus eventos posteriores se aceptan (CA4) |
| E3 | El triage de PAC-217 llega dos veces (EV-0037) | 201 la primera vez y 200 la segunda, con la misma cola (CA3) |
| E4 | El alta EV-9001 llega dos veces | 422 la primera vez, 200 la segunda con el motivo original, y un solo rechazo en la lista |
| E5 | PAC-242 recibe un triage sin llegada (EV-9004) y luego otro con llegada (EV-0118) | El primero se rechaza y el segundo se acepta |
| E6 | Una persona con triage a las 10:00 recibe un inicio de atención de las 09:50 | Rechazado por su hora |
| E7 | Llega EV-0037 con otra categoría | Rechazado con motivo propio, y la categoría no cambia |
| E8 | Los eventos entregados hasta las 12:00 | 161 eventos, 5 duplicados, los 4 rechazos esperados y las 25 personas esperadas en la cola |

E8 cumple CA7, salvo el orden de la cola y las categorías escaladas, que dependen de S3.

## Decisiones aprobadas

| # | Pregunta | Decisión | Razón |
|---|---|---|---|
| Q1 | ¿Qué pasa si llega un `event_id` ya recibido, pero con datos distintos? | Rechazarlo con un motivo propio, sin aplicarlo | Informarlo como duplicado ocultaría que un evento se perdió. Precisa FR3 |
| Q2 | ¿Qué responde un repetido cuyo original fue rechazado? | 200 `duplicado`, con el resultado original y su motivo | Quien reenvía porque no recibió la respuesta se entera de que fue rechazado |
| Q3 | ¿Qué rechazos se muestran en la lista? | Todos los que reciben 422, también los de datos inválidos, sin mostrar los valores inválidos | Nada rechazado pasa desapercibido. Lo que no es un JSON no es un evento y no se lista |
