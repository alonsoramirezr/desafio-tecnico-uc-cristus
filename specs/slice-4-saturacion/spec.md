# Slice 4: avisar la saturación — Especificación

> **Estado:** aprobada el 19-12-2026.
> Detalla una parte de la [`spec.md`](../../spec.md) general. Si ambas se contradicen, se corrige antes de programar.

## Problema

La cola muestra a cada persona, pero nadie avisa cuando se acumulan demasiadas en C3. El jefe de turno tendría que contarlas cada vez que mira.

## Objetivo

Emitir una alerta cuando hay 5 o más personas esperando en C3, sin repetirla a cada rato, y poder consultarla después.

## Fuera de este slice

| Queda para | Qué |
|---|---|
| S5 | Cargar el día completo y comprobar las 11 alertas con un comando (CA8) |
| Hito 2 | Alertas de tiempo excedido, y conservar las alertas al reiniciar (T14) |
| Hito 3 | Avisar en vivo (T18) |
| Hito 5 | Alertas de personas pendientes de box |

## Comportamiento

### Emitir la alerta

- **S4-1.** Después de cada evento aceptado, contar a las personas en espera con categoría **efectiva** C3. Cuentan las C4 que subieron y no las C3 que pasaron a C2. (FR21)
- **S4-2.** Si son 5 o más, emitir una alerta de saturación. (FR21)
- **S4-3.** No emitir otra hasta que pasen al menos 60 minutos desde la última alerta. Con 60 justos sí se emite, si todavía hay 5 o más. (FR22)
- **S4-4.** Las 5 personas y los 60 minutos son valores iniciales y se pueden configurar. Con un valor inválido, como 0 personas, el servicio no inicia. (D34)
- **S4-5.** Usar la hora más reciente ya procesada, tanto para contar como para fechar la alerta. Un evento atrasado no hace retroceder el reloj. (FR21)
- **S4-6.** Un evento rechazado o repetido no evalúa la saturación. (G1)
- **S4-7.** Dejar cada alerta en el log con nivel WARN. (FR38)

### Consultar las alertas

- **S4-8.** Mostrar las alertas emitidas, de la más antigua a la más reciente, con filtro opcional por tipo. Cada una indica su tipo, hora, detalle y los códigos de las personas que estaban en C3, en el orden de la cola. Un tipo que no existe se rechaza. (FR32, D35)

## Cómo sabremos que funciona

| # | Situación | Resultado |
|---|---|---|
| E1 | Hay 4 personas en C3 y luego 5 | Sin alerta con 4, y una alerta con la quinta |
| E2 | Siguen 5 o más personas 59 y 60 minutos después | Con 59 no hay otra alerta, y con 60 sí |
| E3 | Una C4 sube a C3 y completa las 5 | Se emite la alerta con el siguiente evento aceptado |
| E4 | Hay 5 personas C3 originales, pero una ya subió a C2 | Sin alerta |
| E5 | Llega un evento atrasado de otra persona cuando hay 5 | La alerta lleva la hora más reciente, no la del evento |
| E6 | Se reenvía el evento que generó una alerta | No hay otra alerta |
| E7 | Se configuran 3 personas y 30 minutos | La alerta sale con la tercera, y la siguiente a los 30 minutos |
| E8 | Se filtra por un tipo que no existe | 400 con su motivo |
| E9 | Los eventos entregados hasta las 12:00 | 4 alertas: 07:14, 08:18, 10:06 y 11:08 |

## Consecuencias que conviene conocer

- **Durante una saturación larga, la alerta se repite cada 60 minutos o poco más.** Solo se evalúa cuando llega un evento: por eso, la segunda es a las 08:18 y no a las 08:14.
- **Si la sala se descongestiona y se vuelve a llenar antes de 60 minutos, no hay otra alerta.** Ocurre a las 12:35, porque la última fue a las 12:08. La lista entregada lo exige.
- **Un evento muy en el futuro detendría las alertas.** Dejaría la última hora muy adelante, y no volverían a pasar 60 minutos. Se resuelve en T15, junto con la pregunta abierta sobre esos eventos.

## Decisiones aprobadas

| # | Pregunta | Decisión | Razón |
|---|---|---|---|
| V1 | ¿Qué muestra cada alerta? | Tipo, hora, un detalle como `10 personas en espera en C3` y los códigos de esas personas | La cola cambia, y así queda constancia de quiénes esperaban en ese momento |
| V2 | ¿En qué orden se muestran? | De la más antigua a la más reciente | Igual que los rechazos, y que la lista entregada |
| V3 | ¿Qué pasa si se filtra por un tipo que no existe? | Responder 400 con su motivo | Una lista vacía parecería decir que no hay alertas |
| V4 | ¿Se pueden configurar las 5 personas y los 60 minutos? | Sí, con esos valores iniciales | Dependen del tamaño de cada urgencia, igual que los tiempos objetivo |
