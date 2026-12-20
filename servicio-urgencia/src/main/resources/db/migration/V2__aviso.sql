-- Avisos en vivo (plan.md, sección 4, y spec.md, D42). Se escriben con el procesamiento bloqueado, así que los números
-- se confirman en orden y una conexión puede retomar desde el último que recibió (G3).
create table aviso (
    id           bigserial primary key,
    tipo         varchar(30) not null,
    hora         timestamptz not null,
    detalle      text        not null,
    -- Códigos separados por coma: solo tienen letras, números y guiones (FR36).
    paciente_ids text        not null
);
