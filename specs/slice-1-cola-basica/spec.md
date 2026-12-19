# Slice 1: ver quién espera — Especificación

> **Estado:** aprobada el 17-12-2026.
> Detalla una parte de la [`spec.md`](../../spec.md) general. Si ambas se contradicen, se corrige antes de programar.

## Problema

El jefe de turno no tiene una lista confiable de quién espera ni en qué orden. Este slice entrega la primera versión: recibir llegadas y triages, y mostrar la cola.

## Objetivo

Enviar una llegada y un triage, consultar la cola y ver a la persona en la posición correcta, con su tiempo de espera.

## Fuera de este slice

| Queda para | Qué |
|---|---|
| S2 | Inicio de atención, alta y hospitalización; reconocer repetidos; horas desordenadas de una misma persona; consultar rechazos |
| S3 | Escalamiento |
| S4 y S5 | Saturación y carga del día completo |
| Hitos siguientes | Conservar los datos al reiniciar y pedir box |

## Comportamiento

### Recibir eventos

- **S1-1.** Aceptar una `llegada` de una persona sin registro: queda en estado *Llegó* y todavía no aparece en la cola. (FR1)
- **S1-2.** Aceptar un `triage`, con categoría de 1 a 5, de una persona en *Llegó*: pasa a *En espera* y entra a la cola. (FR1, FR8)
- **S1-3.** Rechazar con su motivo, sin cambiar nada, una segunda llegada, un triage sin llegada o un segundo triage. (FR4)
- **S1-4.** Rechazar con su motivo un evento con tipo desconocido, datos faltantes o valores inválidos. (FR2, FR36)
- **S1-5.** Rechazar `inicio_atencion`, `alta` y `hospitalizacion` con el motivo «todavía no disponible».
- **S1-6.** Interpretar la hora sin zona como hora de Chile continental y aceptar horas con zona. (D24)

### Ver la cola

- **S1-7.** Mostrar a todas las personas en espera, ordenadas por: categoría, mayor espera, llegada más temprana y orden de registro del triage. (FR8)
- **S1-8.** Mostrar de cada persona su código, categoría original, hora de llegada y de triage, minutos de espera y si excedió su tiempo objetivo. Esperar justo el objetivo no es excederlo. (FR7, FR9)
- **S1-9.** Permitir consultar la cola en un instante dado. Si es anterior al último evento aceptado, rechazar la consulta. (P1)

Sin escalamiento, la categoría efectiva es igual a la original, por lo que el tercer desempate de FR8 (categoría original más grave) no se nota hasta S3.

## Cómo sabremos que funciona

| # | Situación | Resultado |
|---|---|---|
| E1 | Solo llega PAC-201 | Aceptado, y la cola sigue vacía |
| E2 | PAC-201 llega a las 06:00, tiene triage C3 a las 06:12 y se consulta a las 07:12 | Aparece con 60 min y sin exceder |
| E3 | Lo mismo, consultado a las 07:13 | 61 min y excedida |
| E4 | Llegan PAC-101 a PAC-104 y se consulta a las 11:05 | PAC-103, PAC-101, PAC-104, PAC-102 |
| E5 | PAC-229 y PAC-232 empatan en categoría y hora de triage | Va primero quien llegó antes |
| E6 | Triage de una persona que no ha llegado | Rechazado con motivo, y la cola no cambia |
| E7 | Alta de una persona en espera | Rechazada: «todavía no disponible» |

E4 todavía no es CA1: en S3, PAC-104 escala a C3 y pasa delante de PAC-101. Ver ese cambio será la prueba de que el escalamiento funciona.

## Decisiones aprobadas

| # | Decisión | Razón |
|---|---|---|
| P1 | Consultar la cola en un instante anterior al último evento aceptado se rechaza | Se guarda el estado actual, no el de cada momento: la cola mostrada sería falsa (D28) |
| P2 | Si no se indica un instante, se usa la hora del último evento aceptado, hasta agregar el reloj configurable (T15) | Con la hora real todos figurarían atrasados, porque los datos son del 16-12-2026 |
| P3 | La espera se muestra y se compara en minutos completos, y se ordena con la hora exacta | El número mostrado siempre explica la decisión (D29) |
| P4 | Los campos de escalamiento y box se agregan cuando funcionen | No mostrar información que aún no es real |
| P5 | Un texto que no es JSON recibe 400 y uno de más de 10 KB recibe 413 | El 422 queda para eventos comprendidos y rechazados |
| P6 | Una hora que no existió por el cambio de hora se rechaza (D30) | No se inventa una hora. Se revisa en T15 |
| P7 | Los campos de más se ignoran y la categoría se acepta solo como número entero (D31) | Respeta el formato de los datos entregados |
| P8 | Un segundo triage se rechaza, aunque traiga otra categoría | El enunciado no dice si la persona conservaría su tiempo de espera, y es una decisión clínica. No ocurre en los datos |
| P9 | La cola muestra la hora de llegada y la de triage | Permiten comprobar la espera y entender los empates (D32) |

## Preguntas abiertas

Qué hacer con un evento cuya hora está muy en el futuro: se decide en T15.
