CREATE TABLE perfil_simulacion (
    usuario VARCHAR(64) PRIMARY KEY,
    rol VARCHAR(32) NOT NULL CHECK (rol IN ('SOPORTE', 'ADMIN_PERMISOS')),
    tribunal_id VARCHAR(16) NOT NULL
);

INSERT INTO perfil_simulacion VALUES ('soporte-demo', 'SOPORTE', 'CIVIL-01'), ('admin-demo', 'ADMIN_PERMISOS', 'CIVIL-01');
