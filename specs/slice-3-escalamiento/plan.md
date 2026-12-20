# Slice 3: subir a quien espera demasiado — Plan

> **Estado:** aprobado el 19-12-2026.
> Implementa la [spec del slice](spec.md) y sigue el [`plan.md`](../../plan.md) general.

## Recorrido de una consulta

```mermaid
flowchart LR
  A[Personas en espera] --> B[Calcular la espera de cada una]
  B --> C{¿C3 a C5 y más del doble?}
  C -->|sí| D[Sube una categoría, con su motivo]
  C -->|no| E[Conserva su categoría]
  D --> F[Ordenar por categoría efectiva]
  E --> F
  F --> G[Responder la cola]
```

Hoy se ordena primero y se calcula después. Debe invertirse, porque la categoría efectiva depende de la espera.

Nada se guarda. Como cada consulta parte de la categoría original, es imposible subir dos veces.

## Piezas

| Paquete | Pieza | Cambio | Tarea |
|---|---|---|---|
| `domain.model` | `Escalamiento` | Nuevo: la regla, de qué categoría a cuál se sube y el motivo | T6 |
| | `Categoria` | Se agrega `masGrave`, la categoría inmediatamente superior | T6 |
| | `PersonaEnCola` | Se agregan el escalamiento, si lo hay, y la categoría efectiva | T6 |
| | `Cola` | Calcular antes de ordenar, y ordenar por categoría efectiva | T7b |
| `infrastructure.web.dto` | `PersonaEnColaResponse` | Se agregan los tres campos | T7b |

No cambian el servicio, el repositorio, el controlador ni la recepción de eventos.

## Respuesta

Cada persona de `GET /api/v1/cola` agrega `categoria_efectiva`, `escalada` y `motivo`:

```json
{
  "paciente_id": "PAC-104",
  "categoria_original": 4,
  "categoria_efectiva": 3,
  "escalada": true,
  "motivo": "escalada de C4 a C3: espera 245 min > 2 x 120 min",
  "hora_llegada": "2026-12-16T06:55:00-03:00",
  "hora_triage": "2026-12-16T07:00:00-03:00",
  "espera_min": 245,
  "excedio_objetivo": true
}
```

Si no escaló, `escalada` es `false` y `motivo` es `null`.

## Pruebas

| Nivel | Qué comprueba | Ejemplos |
|---|---|---|
| Dominio | El doble exacto y un minuto más en C3, C4 y C5; segundos incompletos; C1 y C2 sin escalar; una sola subida; motivo exacto; cada desempate | E2 a E6 |
| HTTP | CA1 y CA2, y las 25 personas de las 12:00 comparadas con `ejemplos_aceptacion.json` | E1, E2, E7 |

Cambian dos pruebas de `ColaControllerTest`. La del ejemplo E4 del slice 1 esperaba el orden sin escalamiento y pasa a ser CA1. La de E2 y E3 compara la respuesta completa y debe incluir los campos nuevos.

## Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| N1 | La regla va en una pieza propia, `Escalamiento`, y no dentro de `PersonaEnCola` | Se prueba y se explica sola, y el hito 2 la usará para guardar cada escalamiento (T14) |
| N2 | El motivo se escribe en el dominio, no en la respuesta HTTP | El mismo texto se guardará en el historial |
