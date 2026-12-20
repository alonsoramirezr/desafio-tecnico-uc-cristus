# Slice 3: subir a quien espera demasiado — Especificación

> **Estado:** aprobada el 19-12-2026.
> Detalla una parte de la [`spec.md`](../../spec.md) general. Si ambas se contradicen, se corrige antes de programar.

## Problema

Hoy la cola ordena solo por la categoría del triage. Una persona C4 que espera cuatro horas sigue detrás de toda persona C3, aunque esta acabe de llegar, y nadie lo nota.

## Objetivo

Que quien espera más del doble de su objetivo suba en la cola, y que se vea por qué subió.

## Fuera de este slice

| Queda para | Qué |
|---|---|
| S4 | Alerta de saturación, que cuenta por categoría efectiva |
| S5 | Cargar el día completo con un comando |
| Hito 2 | Guardar cuándo se detectó cada escalamiento, alertas de tiempo excedido y revisión periódica (T14, T15) |
| Hito 5 | Situación de box de cada persona |

Hasta T15, una consulta sin `?en=` usa la hora del último evento aceptado. Si no llegan eventos, un escalamiento nuevo solo se ve al indicar un instante.

## Comportamiento

### Escalar

- **S3-1.** Una persona con categoría original C3, C4 o C5 que espera **más** del doble de su objetivo sube una categoría: desde los 121, 241 y 481 minutos. Con el doble exacto no sube. (FR10)
- **S3-2.** Sube una sola vez, aunque siga esperando. C1 y C2 nunca suben. (FR10)
- **S3-3.** La categoría original no cambia. La efectiva se calcula en cada consulta y no se guarda. (FR10)
- **S3-4.** El exceso de objetivo se sigue midiendo contra la categoría original. (FR7, D8)

### Ordenar y mostrar

- **S3-5.** Ordenar la cola por: categoría efectiva, mayor espera, categoría original más grave, llegada más temprana y orden de registro del triage. (FR8, D16)
- **S3-6.** Mostrar además, de cada persona, su categoría efectiva, si fue escalada y el motivo. (FR9, FR11)

## Cómo sabremos que funciona

| # | Situación | Resultado |
|---|---|---|
| E1 | PAC-101 a PAC-104 a las 11:05 | El orden es PAC-103, PAC-104, PAC-101, PAC-102 (CA1) |
| E2 | PAC-104, con 245 min en C4 | Figura como C3, con motivo `escalada de C4 a C3: espera 245 min > 2 x 120 min` (CA2) |
| E3 | Una persona C4 con 240 min y luego con 241 | Con 240 sigue en C4, y con 241 figura como C3 |
| E4 | Una persona C4 con 600 min | Sigue como C3, no llega a C2 |
| E5 | Personas C1 y C2 con varias horas de espera | No escalan |
| E6 | Una persona C2 y una C3 escalada, con la misma hora de triage | Va primero la C2 original |
| E7 | Los eventos entregados hasta las 12:00 | Las 25 personas en el orden esperado, 6 de ellas escaladas (completa CA7) |

## Consecuencia que conviene conocer

Dentro de una misma categoría efectiva manda la espera. Por eso, una persona C3 escalada pasa delante de una C2 original que espera menos: a las 12:00, PAC-204 (C3, 336 min) va antes que PAC-225 (C2, 191 min). La cola entregada como ejemplo lo exige. A lo largo del día les ocurre a 16 personas C2. Una persona C1 nunca queda detrás.

## Decisiones aprobadas

| # | Pregunta | Decisión | Razón |
|---|---|---|---|
| R1 | ¿Con qué nombres se muestra el escalamiento? | `categoria_efectiva`, `escalada` y `motivo`, este último `null` si no escaló | Son los nombres de `ejemplos_aceptacion.json`, y permiten comparar directamente |
| R2 | ¿El «doble» se puede configurar? | No: queda fijo, con un nombre en el código. Los tiempos objetivo siguen configurables | El enunciado fija la regla, y no hay otro valor pedido |
| R3 | Una C2 original y una C3 escalada tienen la misma hora de triage. ¿Quién va primero? | La C2 original, como indica D16 | Alguien la evaluó como más grave, y la otra subió solo por esperar |
