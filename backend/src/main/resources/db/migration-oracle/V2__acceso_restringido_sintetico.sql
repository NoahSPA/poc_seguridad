CREATE TABLE perfil_judicial (
    usuario VARCHAR2(64) PRIMARY KEY,
    rol VARCHAR2(32) NOT NULL CHECK (rol IN ('CONSULTA', 'LECTOR_RESERVADO', 'ADMIN_PERMISOS')),
    tribunal_id VARCHAR2(16) NOT NULL
);

CREATE TABLE causa_restringida (
    rit VARCHAR2(16) PRIMARY KEY,
    tribunal_id VARCHAR2(16) NOT NULL,
    clasificacion VARCHAR2(16) NOT NULL CHECK (clasificacion IN ('RESERVADA', 'SENSIBLE'))
);

INSERT INTO perfil_judicial (usuario, rol, tribunal_id) VALUES
    ('consulta-demo', 'CONSULTA', 'CIVIL-01');
INSERT INTO perfil_judicial (usuario, rol, tribunal_id) VALUES
    ('lector-civil', 'LECTOR_RESERVADO', 'CIVIL-01');
INSERT INTO perfil_judicial (usuario, rol, tribunal_id) VALUES
    ('lector-laboral', 'LECTOR_RESERVADO', 'LABORAL-01');

INSERT INTO causa_restringida (rit, tribunal_id, clasificacion) VALUES
    ('C-310-2026', 'CIVIL-01', 'RESERVADA');
INSERT INTO causa_restringida (rit, tribunal_id, clasificacion) VALUES
    ('O-410-2026', 'LABORAL-01', 'SENSIBLE');