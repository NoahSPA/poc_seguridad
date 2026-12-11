CREATE TABLE perfil_simulacion (
    usuario VARCHAR2(64) PRIMARY KEY,
    rol VARCHAR2(32) NOT NULL CHECK (rol IN ('SOPORTE', 'ADMIN_PERMISOS')),
    tribunal_id VARCHAR2(16) NOT NULL
);

INSERT INTO perfil_simulacion VALUES ('soporte-demo', 'SOPORTE', 'CIVIL-01');
INSERT INTO perfil_simulacion VALUES ('admin-demo', 'ADMIN_PERMISOS', 'CIVIL-01');