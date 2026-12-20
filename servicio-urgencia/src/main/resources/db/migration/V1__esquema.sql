-- Estado de la urgencia (plan.md, sección 4). Las horas se guardan como instantes.

-- Cada evento tal como llegó, con su resultado. El correlativo da el orden de registro.
create table evento (
    orden       bigserial primary key,
    event_id    varchar(50),
    paciente_id varchar(50),
    tipo        text,
    fecha_hora  timestamptz,
    categoria   integer,
    box         varchar(50),
    motivo      text,
    codigo      varchar(50)
);
-- Un event_id se aplica una sola vez (FR3). Solo puede repetirse en el rechazo por reutilizarlo con otros datos (D33).
create unique index evento_event_id_unico on evento (event_id)
    where codigo is distinct from 'EVENT_ID_REUTILIZADO';
create index evento_rechazado on evento (orden) where codigo is not null;

create table persona (
    paciente_id  varchar(50) primary key,
    estado       varchar(20) not null,
    hora_llegada timestamptz not null,
    categoria    varchar(2),
    hora_triage  timestamptz,
    orden_triage bigint,
    ultima_hora  timestamptz not null,
    box          varchar(50)
);
create index persona_estado on persona (estado);

create table alerta (
    id          bigserial primary key,
    tipo        varchar(30) not null,
    hora        timestamptz not null,
    detalle     text        not null,
    -- Códigos separados por coma: solo tienen letras, números y guiones (FR36).
    paciente_ids text       not null,
    -- La persona de una alerta de tiempo excedido.
    paciente_id varchar(50)
);
-- Una sola alerta de tiempo excedido por persona (FR12 y D8).
create unique index alerta_tiempo_excedido_unica on alerta (paciente_id) where tipo = 'TIEMPO_EXCEDIDO';

-- Historial de cada persona, al que solo se agrega (FR26).
create table historial (
    id          bigserial primary key,
    paciente_id varchar(50) not null,
    hora        timestamptz,
    tipo        varchar(30) not null,
    detalle     text        not null,
    event_id    varchar(50)
);
create index historial_paciente on historial (paciente_id, id);
-- Un solo registro de escalamiento por persona: nadie escala dos veces (FR10).
create unique index historial_escalamiento_unico on historial (paciente_id) where tipo = 'ESCALAMIENTO';

-- Fila única: su bloqueo procesa los eventos de a uno, también entre varias copias del servicio (C4).
create table control (
    id          smallint primary key check (id = 1),
    ultima_hora timestamptz
);
insert into control (id) values (1);

-- Último desempate de la cola (D16).
create sequence orden_triage;
