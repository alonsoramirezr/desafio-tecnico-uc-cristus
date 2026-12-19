# Slice 2: confiar en los eventos — Plan

> **Estado:** aprobado el 19-12-2026.
> Implementa la [spec del slice](spec.md) y sigue el [`plan.md`](../../plan.md) general.

## Recorrido de un evento

```mermaid
flowchart TD
  A[Llega un evento] --> B{¿Ya llegó ese event_id?}
  B -->|sí, con los mismos datos| C[200 duplicado]
  B -->|sí, con otros datos| R[422 rechazado]
  B -->|no| D{¿Datos válidos?}
  D -->|no| R
  D -->|sí| E{¿Sigue la tabla de estados?}
  E -->|no| R
  E -->|sí| F{¿Hora anterior a la última de la persona?}
  F -->|sí| R
  F -->|no| G[201 aceptado]
  R --> H[(Se guarda el resultado)]
  G --> H
```

Todo ocurre dentro del mismo `synchronized`: si dos copias de un evento llegan a la vez, una se aplica y la otra se informa como duplicada.

## Tabla de estados

Los cruces vacíos se aceptan. Los demás se rechazan con el código indicado.

| Evento | Sin registro | Llegó | En espera | En atención | Egresada |
|---|---|---|---|---|---|
| `llegada` | | `LLEGADA_REPETIDA` | `LLEGADA_REPETIDA` | `LLEGADA_REPETIDA` | `LLEGADA_REPETIDA` |
| `triage` | `TRIAGE_SIN_LLEGADA` | | `TRIAGE_REPETIDO` | `TRIAGE_REPETIDO` | `TRIAGE_REPETIDO` |
| `inicio_atencion` | `INICIO_SIN_TRIAGE` | `INICIO_SIN_TRIAGE` | | `INICIO_REPETIDO` | `INICIO_REPETIDO` |
| `alta`, `hospitalizacion` | `EGRESO_SIN_ATENCION` | `EGRESO_SIN_ATENCION` | `EGRESO_SIN_ATENCION` | | `EGRESO_REPETIDO` |

Otros códigos nuevos: `HORA_ANTERIOR` y `EVENT_ID_REUTILIZADO`. Desaparece `TIPO_NO_DISPONIBLE`.

## Piezas

| Paquete | Pieza | Cambio | Tarea |
|---|---|---|---|
| `domain.model` | `Persona` | Se agregan `iniciarAtencion` y `egresar`, y la hora de su último evento aceptado | T5 |
| | `EventoRecibido` | Nuevo: los datos de un evento tal como llegó. Sirve para comparar repetidos | T5b |
| | `EventoRegistrado` | Nuevo: un evento recibido y su resultado, con motivo y código si se rechazó | T5b |
| | `Registro` | Nuevo: lo que se responde al recibir un evento: su resultado y si era un repetido | T5b |
| `domain.ports.in` | `EventoUseCase` | `registrar` informa si era un repetido. Se agregan `rechazar`, para los datos inválidos que detecta la capa web, y `listarRechazos` | T5b, T17a |
| `domain.ports.out` | `UrgenciaRepositoryPort` | Guardar y buscar eventos registrados, y listar los rechazados | T5b, T17a |
| `domain.service` | `EventoServiceImpl` | Seguir el recorrido de arriba | T5, T5b |
| `infrastructure.web` | `EventoController` | Responder 200 a un repetido y registrar los datos inválidos como rechazos | T5b |
| | `RechazoController` | Nuevo: `GET /api/v1/rechazos` | T17a |

## Respuestas

`POST /api/v1/eventos` con un repetido responde 200. Si el original fue aceptado, no lleva `motivo` ni `codigo`:

```json
{"event_id": "EV-9001", "resultado": "duplicado", "resultado_original": "rechazado", "motivo": "PAC-240 no está en atención", "codigo": "EGRESO_SIN_ATENCION"}
```

`GET /api/v1/rechazos` responde 200. Un dato inválido o ausente se muestra como `null`:

```json
{
  "rechazos": [
    {
      "event_id": "EV-9001",
      "paciente_id": "PAC-240",
      "tipo": "alta",
      "fecha_hora": "2026-12-16T09:00:00-03:00",
      "motivo": "PAC-240 no está en atención",
      "codigo": "EGRESO_SIN_ATENCION"
    }
  ]
}
```

## Pruebas

| Nivel | Qué comprueba | Ejemplos |
|---|---|---|
| Dominio | Las 25 combinaciones de estado y evento, el límite exacto de la hora, repetidos y dos copias simultáneas | E1, E4 a E7 |
| HTTP | Recorrido completo con los datos entregados | E1 a E8 |

## Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| L1 | `Persona` agrega solo la hora de su último evento. El box y las horas de atención y egreso se agregan en el hito 2, cuando se usen | Evita guardar datos que nada lee todavía. Posterga parte de J5 |
| L2 | Se revisa primero el estado y después la hora | «No tiene triage» explica mejor el problema que «llegó con hora anterior» |
| L3 | Al comparar repetidos, la hora se compara como instante | `09:00` y `09:00-03:00` son la misma hora escrita de dos formas |
| L4 | Un valor de otro tipo, como `"categoria": "3"`, se lista como rechazo sin `event_id` | El JSON no se alcanza a convertir, así que tampoco se pueden reconocer sus repetidos |

## Para el hito 2

La tabla `evento` tiene `event_id` único, pero Q1 guarda también los rechazos por reutilización. La unicidad deberá excluirlos.

## Para el hito 5

`GlobalExceptionHandler` registra como evento rechazado todo JSON con un valor de otro tipo, porque hoy solo `POST /api/v1/eventos` recibe uno. Al agregar `POST /api/v1/asignaciones` (T25), deberá distinguirlos.
