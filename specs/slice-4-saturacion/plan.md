# Slice 4: avisar la saturación — Plan

> **Estado:** aprobado el 19-12-2026.
> Implementa la [spec del slice](spec.md) y sigue el [`plan.md`](../../plan.md) general.

## Recorrido

```mermaid
flowchart TD
  A[Llega un evento] --> B{¿Aceptado y no repetido?}
  B -->|no| F[Responder]
  B -->|sí| C[Calcular la cola a la hora más reciente]
  C --> D{¿5 o más en C3 efectiva?}
  D -->|no| F
  D -->|sí| E{¿60 min desde la última alerta?}
  E -->|no| F
  E -->|sí, o no hay ninguna| G[Guardar la alerta]
  G --> F
```

Se usa la misma `Cola` que ve el jefe de turno, así que la alerta y la cola nunca cuentan distinto. Todo ocurre dentro del `synchronized` que ya procesa los eventos de a uno: dos eventos simultáneos no pueden emitir dos alertas.

## Piezas

| Paquete | Pieza | Cambio | Tarea |
|---|---|---|---|
| `domain.model` | `TipoAlerta` | Nuevo: por ahora, solo `SATURACION` | T9 |
| | `Alerta` | Nuevo: tipo, hora, detalle y códigos de las personas | T9 |
| | `ReglaSaturacion` | Nuevo: cuántas personas y cuánta pausa, y decide si corresponde una alerta | T9 |
| | `Registro` | Agrega las alertas que emitió el evento | T9 |
| `domain.ports.out` | `UrgenciaRepositoryPort` | Guardar alertas, listarlas y buscar la última de un tipo | T9 |
| `domain.service` | `EventoServiceImpl` | Evaluar la saturación después de cada evento aceptado | T9 |
| `infrastructure.config` | `UrgenciaProperties`, `BeanConfig` | Leer los valores configurables | T9 |
| `infrastructure.web` | `EventoController` | Escribir en el log cada alerta emitida | T9 |
| `domain` | `AlertaUseCase`, `AlertaServiceImpl` | Nuevos: listar alertas, con filtro por tipo | T17b |
| `infrastructure.web` | `AlertaController` y sus DTO | Nuevos: `GET /api/v1/alertas` | T17b |

También cambia `InMemoryUrgenciaRepository` (T9), y la colección de Postman suma un request (T17b).

## Configuración

```yaml
urgencia:
  saturacion:
    personas: 5
    pausa: 60m
```

Con menos de 1 persona o una pausa negativa, el servicio no inicia.

## Respuesta

`GET /api/v1/alertas` y `GET /api/v1/alertas?tipo=SATURACION` responden 200:

```json
{
  "alertas": [
    {
      "tipo": "SATURACION",
      "hora": "2026-12-16T07:14:00-03:00",
      "detalle": "5 personas en espera en C3",
      "paciente_ids": ["PAC-201", "PAC-204", "…"]
    }
  ]
}
```

Un tipo que no existe responde 400 con código `TIPO_ALERTA_DESCONOCIDO`. La respuesta de `POST /api/v1/eventos` no cambia.

En el log, con nivel WARN:

```text
alerta=SATURACION evento=EV-0031 personas=5 hora=2026-12-16T10:14:00Z
```

## Pruebas

| Nivel | Qué comprueba | Ejemplos |
|---|---|---|
| Dominio | 4 y 5 personas, 59 y 60 minutos, escalamientos que suman y restan, evento atrasado, rechazado y repetido, valores configurados e inválidos | E1 a E7 |
| HTTP | Lista, filtro, tipo inexistente y las 4 alertas hasta las 12:00 | E8, E9 |

## Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| W1 | La saturación se evalúa en `EventoServiceImpl`, y la regla va en una pieza propia, `ReglaSaturacion` | Debe ocurrir junto con el evento, sin otro entre medio. La regla se prueba sola |
| W2 | El dominio entrega las alertas emitidas en `Registro`, y el controlador las escribe en el log | Es como ya se registran los eventos, y el dominio sigue sin depender de herramientas de log |
