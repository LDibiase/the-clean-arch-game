-- La cuenta de rondas pasa a ser de toda la partida: un combate nuevo empieza donde va la cuenta, no en 0, y así un
-- número de ronda nunca vale en dos combates. Corre sobre una tabla con datos, así que es aditiva y con default: una
-- fila escrita sin nombrar la columna (por ejemplo, por la versión anterior mientras arranca la nueva) empieza en 0.
alter table partida add column rondas_jugadas int not null default 0;

-- Una partida con un combate guardado sigue la cuenta desde la ronda de ese combate: el próximo lanzamiento de un
-- combate en curso no se rechaza y el combate siguiente no repite sus rondas.
update partida set rondas_jugadas = combate_ronda where combate_ronda is not null;
