-- Ritmo de juego del torneo (p. ej. 90+30: minutos + segundos por jugada); vacío = sin relojes
ALTER TABLE torneo ADD COLUMN ritmo VARCHAR(20);
-- Cuándo el árbitro principal inició la partida (arranca la lectura de los celulares y los relojes)
ALTER TABLE partida ADD COLUMN iniciada_en DATETIME(6);
-- Lo que informa el celular: BUSCANDO, DETECTADO o LEYENDO
ALTER TABLE dispositivo ADD COLUMN deteccion VARCHAR(20);
