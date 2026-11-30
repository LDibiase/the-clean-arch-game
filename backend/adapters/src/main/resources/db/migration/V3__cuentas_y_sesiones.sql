-- Cuentas de jugador (apodo y hash de la contraseña) y sus sesiones. De la sesión solo se guarda el hash del token.
-- Las sesiones del admin no pertenecen a ningún jugador: jugador_id es null.
create table cuenta (
    jugador_id        uuid         primary key,
    apodo             varchar(20)  not null,
    apodo_normalizado varchar(20)  not null unique,
    hash_contrasena   varchar(100) not null,
    creada_en         timestamptz  not null
);

create table sesion (
    hash_token  varchar(64) primary key,
    jugador_id  uuid        references cuenta (jugador_id) on delete cascade,
    es_admin    boolean     not null,
    creada_en   timestamptz not null,
    vence_en    timestamptz not null
);

create index sesion_por_jugador on sesion (jugador_id);
create index sesion_por_vencimiento on sesion (vence_en);
