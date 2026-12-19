# Slice 1: ver quién espera — Plan

> **Estado:** aprobado el 17-12-2026.
> Implementa la [spec del slice](spec.md) y sigue el [`plan.md`](../../plan.md) general.

## Recorrido

```mermaid
flowchart LR
  T[POST /api/v1/eventos] --> Q["EventoRequest + @Valid"] --> R[EventoServiceImpl]
  R --> E[Evento] --> P[Persona]
  R --> U[(UrgenciaRepositoryPort)]
  J[GET /api/v1/cola] --> C[ColaServiceImpl] --> U
  C --> O[Cola]
```

## Piezas

| Paquete | Pieza | Responsabilidad | Tarea |
|---|---|---|---|
| `domain.model` | `Evento` | Los cinco tipos de evento, como tipo cerrado. `crear` revisa los datos propios de cada tipo | T3, T4 |
| | `Categoria`, `Estado` | Valores posibles | T3 |
| | `Persona` | Estado y horas de cada etapa. No cambia: cada transición crea una nueva | T3, T7a |
| | `TiemposObjetivo` | Minutos por categoría, recibidos desde fuera | T3 |
| | `Result` | Éxito con su valor, o rechazo con mensaje y código | T4 |
| | `Cola` 🧭 | Las personas en espera en un instante, ya ordenadas | T7a, T8 |
| | `PersonaEnCola` | Minutos de espera de una persona y si excedió su objetivo | T8 |
| `domain.ports.in` | `EventoUseCase`, `ColaUseCase` | Lo que se le puede pedir al dominio | T7a, T8 |
| `domain.service` | `EventoServiceImpl` | Aplicar un evento a la vez | T7a |
| | `ColaServiceImpl` | Elegir el instante y armar la cola | T8 |
| `domain.ports.out` | `UrgenciaRepositoryPort` | Buscar y guardar personas, última hora y número del último triage | T7a |
| `infrastructure.persistence` | `InMemoryUrgenciaRepository` | Implementación hasta el hito 2. Ahí la reemplaza un adaptador JPA y esta pasa a las pruebas | T7a |
| `infrastructure.web` | `EventoRequest` (en `dto`) | Campos del JSON, con validación de los datos comunes | T4 |
| | `FechaHoraParser` | Convertir el texto de una hora en un instante; también servirá para `?en=` | T4 |
| | `EventoController`, `ColaController`, `GlobalExceptionHandler` | Traducir entre HTTP y los casos de uso | T16, T8 |
| | `LimiteDeTamanoFilter` | Cortar la lectura de una petición de más de 10 KB | T16 |
| `infrastructure.config` | `BeanConfig`, `UrgenciaProperties` | Crear los servicios y leer `application.yaml` | T3, T7a |

Las dependencias van siempre hacia el dominio, y ArchUnit lo comprueba.

## Respuestas

`POST /api/v1/eventos` responde 201 o 422:

```json
{"event_id": "EV-0005", "resultado": "rechazado", "motivo": "PAC-201 no tiene una llegada registrada", "codigo": "TRIAGE_SIN_LLEGADA"}
```

Los errores que no son un evento rechazado responden solo `motivo` y `codigo`: 400 si no es JSON, 413 si supera 10 KB y 500, sin detalles internos, ante una falla propia.

`GET /api/v1/cola?en=2026-12-16T11:05` responde 200, o 400 si el instante es inválido o anterior al último evento aceptado:

```json
{
  "instante": "2026-12-16T11:05:00-03:00",
  "personas": [
    {
      "paciente_id": "PAC-103",
      "categoria_original": 2,
      "hora_llegada": "2026-12-16T10:15:00-03:00",
      "hora_triage": "2026-12-16T10:20:00-03:00",
      "espera_min": 45,
      "excedio_objetivo": true
    }
  ]
}
```

Se informa el instante porque puede no haberlo indicado quien consulta. Si aún no hay eventos, es `null` y la lista está vacía.

## Un evento a la vez

`EventoServiceImpl` procesa un evento por vez (C4). En memoria se logra con un bloqueo dentro del programa; el hito 2 lo reemplaza por la fila `control`.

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
| K3 | Si un evento tiene varios errores, se informa el primero | Es más simple y sigue el estilo de `Result`. A cambio, quien envía podría tener que corregir más de una vez, y cada corrección exige un `event_id` nuevo (D10). Reemplaza la decisión inicial de informarlos todos |
| R1 | Un rechazo incluye un código además del motivo | Otro programa puede reaccionar al código aunque cambie el texto |
| R2 | Un valor de otro tipo, como `"categoria": "3"`, responde 422 | El 400 queda solo para lo que no es JSON (P5) |
| R3 | El límite de 10 KB se cuenta al leer, sin exigir que la petición declare su tamaño | Exigirlo rechazaría a clientes válidos que envían por partes |
| K4 | El puerto hacia los datos se crea desde ahora | El hito 2 cambia la memoria por PostgreSQL sin tocar las reglas |
