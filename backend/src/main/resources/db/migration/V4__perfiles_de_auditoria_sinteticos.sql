CREATE TABLE perfil_auditor (
    usuario VARCHAR(64) PRIMARY KEY
);

INSERT INTO perfil_auditor (usuario) VALUES ('auditor-demo');

CREATE TABLE dispositivo_auditoria_sintetico (
    usuario VARCHAR(64) PRIMARY KEY,
    referencia VARCHAR(64) NOT NULL
);

INSERT INTO dispositivo_auditoria_sintetico (usuario, referencia) VALUES
    ('lector-civil', 'equipo-civil-sintetico'),
    ('lector-laboral', 'equipo-laboral-sintetico'),
    ('auditor-demo', 'equipo-auditoria-sintetico');
