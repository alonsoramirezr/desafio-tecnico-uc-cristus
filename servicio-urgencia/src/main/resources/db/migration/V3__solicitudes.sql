-- Solicitudes de box y llamadas a camas (plan.md, sección 4; spec.md, D54 a D64).

create table solicitud_box (
    paciente_id     varchar(50) primary key,
    -- Una sola clave por persona para todos sus intentos (FR15).
    clave           varchar(50) not null unique,
    situacion       varchar(20) not null,
    box             varchar(50),
    motivo          varchar(30),
    liberacion      varchar(20),
    reservada_hasta timestamptz,
    alertada        boolean     not null,
    creada          timestamptz not null,
    orden           bigserial
);
-- Un box de camas nunca está con dos personas a la vez (FR16).
create unique index solicitud_box_unico on solicitud_box (box)
    where box is not null and liberacion is distinct from 'LIBERADA';

-- Cada llamada a camas, para las métricas (FR27 y D62).
create table intento_camas (
    id          bigserial primary key,
    hora        timestamptz not null,
    operacion   varchar(10) not null,
    paciente_id varchar(50) not null,
    clave       varchar(50) not null,
    numero      integer     not null,
    resultado   varchar(20) not null,
    ms          bigint      not null
);

-- La pausa compartida de las personas pendientes (D-4).
alter table control add column pausa_camas_ms bigint;
alter table control add column proximo_intento_camas timestamptz;
alter table control add column camas_sin_respuesta boolean not null default false;
