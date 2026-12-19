# Slice 1: ver quién espera — Plan

> **Estado:** aprobado el 17-12-2026.
> Implementa la [spec del slice](spec.md) y sigue el [`plan.md`](../../plan.md) general.

## Recorrido

```mermaid
flowchart LR
  T[POST /eventos] --> L[LectorDeEventos] -->|Evento| R[RecibirEvento]
  R --> P[Persona]
  R --> U[(RepositorioUrgencia)]
  J[GET /cola] --> C[ConsultarCola] --> U
  C --> O[Cola]
```

## Piezas

| Paquete | Pieza | Responsabilidad | Tarea |
|---|---|---|---|
| `dominio` | `Evento` | Los cinco tipos de evento, como tipo cerrado | T3 |
| | `Categoria`, `Estado` | Valores posibles | T3 |
| | `Persona` | Estado y horas de cada etapa. No cambia: cada transición crea una nueva | T3, T7a |
| | `TiemposObjetivo` | Minutos por categoría, recibidos desde fuera | T3 |
| | `Resultado` | Aceptado, o rechazado con su motivo | T7a |
| | `Cola` 🧭 | Ordenar, y calcular espera y exceso | T7a, T8 |
| `aplicacion` | `RecibirEvento` | Aplicar un evento a la vez | T7a |
| | `ConsultarCola` | Elegir el instante y armar la cola | T8 |
| | `RepositorioUrgencia` | Puerto: buscar y guardar personas, última hora y número del último triage | T7a |
| `persistencia` | `RepositorioEnMemoria` | Implementación hasta el hito 2 | T7a |
| `api` | `LectorDeEventos` | Validar el JSON y convertirlo en `Evento` | T4 |
| | `EventoController`, `ColaController`, `ManejadorDeErrores` | Traducir entre HTTP y los casos de uso | T16, T8 |

Las dependencias van siempre hacia el dominio, y ArchUnit lo comprueba.

## Respuestas

`POST /eventos` responde 201 o 422:

```json
{"event_id": "EV-0005", "resultado": "rechazado", "motivo": "PAC-201 no tiene una llegada registrada"}
```

`GET /cola?en=2026-12-16T11:05` responde 200, o 400 si el instante es inválido o anterior al último evento aceptado:

```json
{
  "instante": "2026-12-16T11:05:00-03:00",
  "personas": [
    {"paciente_id": "PAC-103", "categoria_original": 2, "espera_min": 45, "excedio_objetivo": true}
  ]
}
```

Se informa el instante porque puede no haberlo indicado quien consulta. Si aún no hay eventos, es `null` y la lista está vacía.

## Un evento a la vez

`RecibirEvento` procesa un evento por vez (C4). En memoria se logra con un bloqueo dentro del programa; el hito 2 lo reemplaza por la fila `control`.

## Pruebas

| Nivel | Qué comprueba | Ejemplos |
|---|---|---|
| Aislamiento | El dominio no usa Spring, JPA ni la hora del sistema | — |
| Dominio | Transiciones, orden, empates y límites exactos | E2, E3, E5, E6 |
| HTTP | Recorrido completo con los datos entregados | E1 a E7 |

## Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| K1 | Los tiempos objetivo se leen de `application.yaml`, y una prueba los compara con el archivo entregado | El servicio no depende de un archivo externo para iniciar |
| K2 | El dominio informa un rechazo como resultado, no con una excepción | Un rechazo es esperable y quien llama debe tratarlo |
| K3 | Si un evento tiene varios errores, se informan todos | Quien envía corrige de una vez; cada corrección exige un `event_id` nuevo (D10) |
| K4 | El puerto hacia los datos se crea desde ahora | El hito 2 cambia la memoria por PostgreSQL sin tocar las reglas |
