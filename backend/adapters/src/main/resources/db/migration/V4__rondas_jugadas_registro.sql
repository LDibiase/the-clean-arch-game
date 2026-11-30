-- Historial de hechizos lanzados, del que salen las estadísticas de cada jugador. Una ronda se anota una sola vez.
create table ronda_jugada (
    id             bigint generated always as identity primary key,
    jugador_id     uuid         not null,
    ronda          int          not null,
    calabozo       int          not null,
    enemigo_id     varchar(100) not null,
    situacion_id   varchar(100) not null,
    hechizo_id     varchar(100) not null,
    efectividad    varchar(20)  not null,
    estado_combate varchar(20)  not null,
    jugada_en      timestamptz  not null,
    unique (jugador_id, ronda)
);
