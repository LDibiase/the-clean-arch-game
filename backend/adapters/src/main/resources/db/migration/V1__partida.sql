create table partida (
    jugador_id              uuid         primary key,
    apodo                   varchar(20)  not null,
    calabozo_actual         int          not null,
    enemigos_vencidos       text         not null,
    camino_elegido          varchar(20),
    terminada               boolean      not null,
    combate_enemigo_id      varchar(100),
    combate_vida_enemigo    int,
    combate_corazones       int,
    combate_cursor          int,
    combate_ronda           int,
    combate_orden_hechizos  text,
    combate_camino          varchar(20),
    combate_estado          varchar(20),
    version                 bigint       not null,
    actualizada_en          timestamptz  not null
);
