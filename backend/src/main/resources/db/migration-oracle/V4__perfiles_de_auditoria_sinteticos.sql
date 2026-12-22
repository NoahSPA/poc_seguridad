CREATE TABLE perfil_auditor (usuario VARCHAR2(64) PRIMARY KEY);
INSERT INTO perfil_auditor VALUES ('auditor-demo');
CREATE TABLE dispositivo_auditoria_sintetico (usuario VARCHAR2(64) PRIMARY KEY, referencia VARCHAR2(64) NOT NULL);
INSERT INTO dispositivo_auditoria_sintetico VALUES ('lector-civil', 'equipo-civil-sintetico');
INSERT INTO dispositivo_auditoria_sintetico VALUES ('lector-laboral', 'equipo-laboral-sintetico');
INSERT INTO dispositivo_auditoria_sintetico VALUES ('auditor-demo', 'equipo-auditoria-sintetico');
