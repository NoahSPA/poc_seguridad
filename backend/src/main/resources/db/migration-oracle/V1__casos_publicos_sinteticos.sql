CREATE TABLE causa_publica (rit VARCHAR2(16) PRIMARY KEY, tipo_procedimiento VARCHAR2(60) NOT NULL, tribunal VARCHAR2(80) NOT NULL, estado VARCHAR2(40) NOT NULL);
INSERT INTO causa_publica VALUES ('C-100-2026', 'Civil', 'Tribunal civil de prueba', 'En tramitación');
INSERT INTO causa_publica VALUES ('O-200-2026', 'Laboral', 'Tribunal laboral de prueba', 'Terminada');
