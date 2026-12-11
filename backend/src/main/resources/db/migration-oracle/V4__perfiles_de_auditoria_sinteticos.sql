CREATE TABLE perfil_auditor (
    usuario VARCHAR2(64) PRIMARY KEY
);

INSERT INTO perfil_auditor (usuario) VALUES ('auditor-demo');

CREATE TABLE dispositivo_auditoria_sintetico (
    usuario VARCHAR2(64) PRIMARY KEY,
    referencia VARCHAR2(64) NOT NULL
);

INSERT INTO dispositivo_auditoria_sintetico (usuario, referencia) VALUES
    ('lector-civil', 'equipo-civil-sintetico');
INSERT INTO dispositivo_auditoria_sintetico (usuario, referencia) VALUES
    ('lector-laboral', 'equipo-laboral-sintetico');
INSERT INTO dispositivo_auditoria_sintetico (usuario, referencia) VALUES
    ('auditor-demo', 'equipo-auditoria-sintetico');