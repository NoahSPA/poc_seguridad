CREATE TABLE perfil_judicial (
    usuario VARCHAR(64) PRIMARY KEY,
    rol VARCHAR(32) NOT NULL CHECK (rol IN ('CONSULTA', 'LECTOR_RESERVADO', 'ADMIN_PERMISOS')),
    tribunal_id VARCHAR(16) NOT NULL
);

CREATE TABLE causa_restringida (
    rit VARCHAR(16) PRIMARY KEY,
    tribunal_id VARCHAR(16) NOT NULL,
    clasificacion VARCHAR(16) NOT NULL CHECK (clasificacion IN ('RESERVADA', 'SENSIBLE'))
);

INSERT INTO perfil_judicial (usuario, rol, tribunal_id) VALUES
    ('consulta-demo', 'CONSULTA', 'CIVIL-01'),
    ('lector-civil', 'LECTOR_RESERVADO', 'CIVIL-01'),
    ('lector-laboral', 'LECTOR_RESERVADO', 'LABORAL-01');

INSERT INTO causa_restringida (rit, tribunal_id, clasificacion) VALUES
    ('C-310-2026', 'CIVIL-01', 'RESERVADA'),
    ('O-410-2026', 'LABORAL-01', 'SENSIBLE');
